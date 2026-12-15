package com.nanya.platform.learning;

import com.nanya.platform.core.auth.AuthenticatedAccount;
import com.nanya.platform.core.certification.Certificates;
import com.nanya.platform.core.common.BadRequestException;
import com.nanya.platform.learning.LearningRepos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Runs quizzes: draws the questions (fixed, or at random from the bank for mock exams),
 * enforces attempts and time limits, corrects, breaks the score down by topic (or by
 * profile dimension for orientation tests), records the progression and issues a
 * certificate when a certifying quiz is passed.
 */
@Service
@RequiredArgsConstructor
public class QuizEngine {

    private final Quizzes quizzes;
    private final Questions questions;
    private final Attempts attempts;
    private final Events events;
    private final Certificates certificates;
    private final ObjectMapper json;

    public record ChoiceView(UUID id, String text) {
    }

    public record QuestionView(UUID id, String text, QuestionType type, double points, String audioUrl, List<ChoiceView> choices) {
    }

    public record Started(UUID attemptId, String quiz, Instant deadline, List<QuestionView> questions) {
    }

    public record AnswerInput(UUID questionId, Set<UUID> choiceIds, String text) {
    }

    public record Correction(UUID questionId, boolean correct, double points, String explanation) {
    }

    public record Result(UUID attemptId, double score, double maxScore, double percent, boolean passed, boolean late,
                         Map<String, Object> breakdown, List<Correction> corrections, String certificateCode) {
    }

    @Transactional
    public Started start(Quiz quiz, UUID accountId) {
        Instant now = Instant.now();
        if (!quiz.isPublished() || (quiz.getAvailableFrom() != null && now.isBefore(quiz.getAvailableFrom()))
                || (quiz.getDueAt() != null && now.isAfter(quiz.getDueAt()))) {
            throw new BadRequestException("Ce questionnaire n'est pas ouvert.");
        }
        if (quiz.getMaxAttempts() != null && attempts.countByQuizIdAndAccountId(quiz.getId(), accountId) >= quiz.getMaxAttempts()) {
            throw new BadRequestException("Nombre d'essais atteint (" + quiz.getMaxAttempts() + ").");
        }
        List<Question> drawn = draw(quiz);
        if (drawn.isEmpty()) {
            throw new BadRequestException("Ce questionnaire n'a pas encore de questions.");
        }
        Attempt a = new Attempt();
        a.setQuiz(quiz);
        a.setAccountId(accountId);
        a.setNumber((int) attempts.countByQuizIdAndAccountId(quiz.getId(), accountId) + 1);
        a.setStartedAt(now);
        a.setDeadline(quiz.getDurationMinutes() == null ? null : now.plus(Duration.ofMinutes(quiz.getDurationMinutes())));
        a.setQuestionIds(drawn.stream().map(q -> q.getId().toString()).collect(Collectors.joining(",")));
        a = attempts.save(a);
        return new Started(a.getId(), quiz.getTitle(), a.getDeadline(), drawn.stream().map(QuizEngine::view).toList());
    }

    private List<Question> draw(Quiz quiz) {
        if (quiz.getDrawTopic() != null) {
            List<Question> bank = new ArrayList<>(questions.findByQuizIsNullAndTopicStartingWith(quiz.getDrawTopic()));
            Collections.shuffle(bank);
            return bank.subList(0, Math.min(bank.size(), quiz.getDrawCount() == null ? 20 : quiz.getDrawCount()));
        }
        return quiz.getQuestions();
    }

    static QuestionView view(Question q) {
        List<ChoiceView> choices = q.getChoices().stream().map(c -> new ChoiceView(c.getId(), c.getText())).toList();
        return new QuestionView(q.getId(), q.getText(), q.getType(), q.getPoints(), q.getAudioUrl(), choices);
    }

    @Transactional
    public Result submit(Attempt attempt, List<AnswerInput> answers) {
        if (attempt.getSubmittedAt() != null) {
            throw new BadRequestException("Déjà rendu.");
        }
        Quiz quiz = attempt.getQuiz();
        Instant now = Instant.now();
        // One minute of grace for the network.
        boolean late = attempt.getDeadline() != null && now.isAfter(attempt.getDeadline().plusSeconds(60));
        Map<UUID, AnswerInput> byQuestion = new HashMap<>();
        if (!late) {
            answers.forEach(a -> byQuestion.put(a.questionId(), a));
        }
        List<Question> list = Arrays.stream(attempt.getQuestionIds().split(",")).map(UUID::fromString)
                .map(id -> questions.findById(id).orElseThrow()).toList();
        double score = 0;
        double max = 0;
        Map<String, int[]> topics = new TreeMap<>();
        Map<String, Integer> dimensions = new TreeMap<>();
        List<Correction> corrections = new ArrayList<>();
        for (Question q : list) {
            AnswerInput in = byQuestion.get(q.getId());
            if (quiz.getType() == QuizType.ORIENTATION) {
                if (in != null && in.choiceIds() != null) {
                    q.getChoices().stream().filter(c -> in.choiceIds().contains(c.getId()) && c.getDimension() != null)
                            .forEach(c -> dimensions.merge(c.getDimension(), 1, Integer::sum));
                }
                continue;
            }
            boolean right = in != null && correct(q, in);
            max += q.getPoints();
            score += right ? q.getPoints() : 0;
            String topic = q.getTopic() == null ? "général" : q.getTopic();
            int[] t = topics.computeIfAbsent(topic, k -> new int[2]);
            t[0] += right ? 1 : 0;
            t[1]++;
            corrections.add(new Correction(q.getId(), right, right ? q.getPoints() : 0, q.getExplanation()));
        }
        attempt.setSubmittedAt(now);
        attempt.setScore(score);
        attempt.setMaxScore(max);
        double percent = max == 0 ? 0 : Math.round(score * 1000 / max) / 10.0;
        attempt.setPassed(quiz.getType() != QuizType.ORIENTATION && percent >= quiz.getPassPercent());
        Map<String, Object> breakdown = new LinkedHashMap<>();
        if (quiz.getType() == QuizType.ORIENTATION) {
            breakdown.putAll(dimensions);
        } else {
            topics.forEach((k, v) -> breakdown.put(k, List.of(v[0], v[1])));
        }
        attempt.setBreakdown(json.writeValueAsString(breakdown));

        ProgressEvent e = new ProgressEvent();
        e.setAccountId(attempt.getAccountId());
        e.setProduct(quiz.getProduct());
        e.setKind(quiz.getType() == QuizType.ORIENTATION ? "ORIENTATION" : "QUIZ");
        e.setRefId(quiz.getId());
        e.setLabel(quiz.getTitle());
        e.setScorePercent(quiz.getType() == QuizType.ORIENTATION ? null : percent);
        events.save(e);

        String code = null;
        if (quiz.isCertifying() && attempt.isPassed()) {
            String holder = AuthenticatedAccount.current().map(AuthenticatedAccount::name).orElse("Apprenant");
            code = certificates.issue(attempt.getAccountId(), holder, quiz.getTitle(), quiz.getProduct().name(), quiz.getId(), percent, null, null)
                    .getVerificationCode();
            ProgressEvent c = new ProgressEvent();
            c.setAccountId(attempt.getAccountId());
            c.setProduct(quiz.getProduct());
            c.setKind("CERTIFICATE");
            c.setRefId(quiz.getId());
            c.setLabel("Certificat : " + quiz.getTitle());
            events.save(c);
        }
        return new Result(attempt.getId(), score, max, percent, attempt.isPassed(), late, breakdown, corrections, code);
    }

    static boolean correct(Question q, AnswerInput in) {
        return switch (q.getType()) {
            case SINGLE_CHOICE, TRUE_FALSE, MULTIPLE_CHOICE -> {
                Set<UUID> expected = q.getChoices().stream().filter(Choice::isCorrect).map(Choice::getId).collect(Collectors.toSet());
                yield in.choiceIds() != null && expected.equals(in.choiceIds());
            }
            case SHORT_ANSWER -> {
                String given = normalize(in.text());
                yield !given.isEmpty() && q.getExpectedAnswer() != null
                        && Arrays.stream(q.getExpectedAnswer().split("\\|")).map(QuizEngine::normalize).anyMatch(given::equals);
            }
        };
    }

    static String normalize(String s) {
        return s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase()
                .replaceAll("[^a-z0-9]+", " ").trim();
    }
}

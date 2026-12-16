package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.learning.LearningRepos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/**
 * The learner side shared by the four NECE platforms: catalogue, course, lessons,
 * exercises, quizzes, progress and the single progression history. One account everywhere.
 */
@Tag(name = "NECE — apprenant")
@RestController
@RequestMapping("/api/learning")
@RequiredArgsConstructor
@Transactional
public class LearnerController {

    private final Subjects subjects;
    private final Levels levels;
    private final Courses courses;
    private final Lessons lessons;
    private final Exercises exercises;
    private final Quizzes quizzes;
    private final Attempts attempts;
    private final Enrolments enrolments;
    private final Progress progress;
    private final Events events;
    private final LearningAccess access;
    private final QuizEngine engine;
    private final ObjectMapper json;

    public record Option(UUID id, String code, String name) {
    }

    public record CourseCard(UUID id, Product product, String title, String description, String subject, String level, String languageCode,
                             String coverImageUrl, boolean free, boolean open, int lessons) {
    }

    public record LessonRow(UUID id, String title, String summary, Integer durationMinutes, boolean completed) {
    }

    public record QuizRow(UUID id, String title, QuizType type, Integer durationMinutes, Integer maxAttempts, long attemptsUsed) {
    }

    public record CourseView(CourseCard course, List<LessonRow> lessons, List<QuizRow> quizzes, List<Map<String, String>> resources,
                             int percentDone) {
    }

    public record ExerciseView(UUID id, String title, String statement, String hint, Difficulty difficulty) {
    }

    public record LessonView(UUID id, UUID courseId, String title, String content, String videoUrl, String audioUrl, List<ExerciseView> exercises) {
    }

    public record CourseProgress(UUID courseId, String title, Product product, int percentDone, Instant lastAccessAt, Instant completedAt) {
    }

    public record HistoryLine(Instant at, Product product, String kind, String label, Double scorePercent) {
    }

    public record AttemptRow(UUID id, String quiz, Product product, Instant at, double score, double maxScore, boolean passed, String breakdown,
                             boolean awaitingGrading, String feedback) {
    }

    private UUID me() {
        return AuthenticatedAccount.current().map(AuthenticatedAccount::id).orElse(null);
    }

    @GetMapping("/subjects")
    public List<Option> subjects() {
        return subjects.findAllByOrderByName().stream().map(s -> new Option(s.getId(), s.getCode(), s.getName())).toList();
    }

    @GetMapping("/{product}/levels")
    public List<Option> levels(@PathVariable Product product) {
        return levels.findByProductOrderByPosition(product).stream().map(l -> new Option(l.getId(), l.getCode(), l.getName())).toList();
    }

    @Operation(summary = "Catalogue d'un produit NECE, avec ce que l'apprenant peut ouvrir")
    @GetMapping("/{product}/courses")
    public List<CourseCard> catalogue(@PathVariable Product product, @RequestParam(required = false) String language) {
        UUID me = me();
        Set<UUID> schools = access.schools(me);
        return courses.catalogue(product, schools.isEmpty() ? List.of(new UUID(0, 0)) : schools).stream()
                .filter(c -> language == null || language.equals(c.getLanguageCode())).map(c -> card(c, me)).toList();
    }

    @GetMapping("/courses/{id}")
    public CourseView course(@PathVariable UUID id) {
        Course c = visible(get(courses, id, "Cours"));
        UUID me = me();
        boolean open = access.canOpen(me, c);
        List<LessonRow> rows = lessons.findByCourseIdOrderByPosition(id).stream().map(l -> new LessonRow(l.getId(), l.getTitle(), l.getSummary(),
                l.getDurationMinutes(), me != null && progress.findByAccountIdAndLessonId(me, l.getId()).map(LessonProgress::isCompleted).orElse(false))).toList();
        List<QuizRow> qs = quizzes.findByCourseIdAndPublishedTrue(id).stream().map(q -> new QuizRow(q.getId(), q.getTitle(), q.getType(),
                q.getDurationMinutes(), q.getMaxAttempts(), me == null ? 0 : attempts.countByQuizIdAndAccountId(q.getId(), me))).toList();
        List<Map<String, String>> res = open ? c.getResources().stream().map(r -> Map.of("title", r.getTitle(), "type", r.getType().name(), "url", r.getUrl())).toList() : List.of();
        if (me != null && open) {
            CourseEnrolment e = enrolments.findByAccountIdAndCourseId(me, id).orElseGet(() -> {
                CourseEnrolment n = new CourseEnrolment();
                n.setAccountId(me);
                n.setCourse(c);
                return n;
            });
            e.setLastAccessAt(Instant.now());
            enrolments.save(e);
        }
        return new CourseView(card(c, me), rows, qs, res, percent(me, c));
    }

    @GetMapping("/lessons/{id}")
    public LessonView lesson(@PathVariable UUID id) {
        Lesson l = get(lessons, id, "Leçon");
        access.require(access.canOpen(me(), visible(l.getCourse())));
        return new LessonView(l.getId(), l.getCourse().getId(), l.getTitle(), l.getContent(), l.getVideoUrl(), l.getAudioUrl(),
                l.getExercises().stream().map(e -> new ExerciseView(e.getId(), e.getTitle(), e.getStatement(), e.getHint(), e.getDifficulty())).toList());
    }

    @Operation(summary = "Afficher la solution d'un exercice (après avoir essayé)")
    @GetMapping("/exercises/{id}/solution")
    public Map<String, String> solution(@PathVariable UUID id) {
        Exercise e = get(exercises, id, "Exercice");
        access.require(access.canOpen(me(), e.getLesson().getCourse()));
        return Map.of("solution", Objects.toString(e.getSolution(), ""));
    }

    @Operation(summary = "Leçon terminée (ou temps passé)")
    @PostMapping("/lessons/{id}/progress")
    public Map<String, Object> lessonProgress(@PathVariable UUID id, @RequestParam(defaultValue = "true") boolean completed,
                                              @RequestParam(defaultValue = "0") long seconds) {
        UUID me = AuthenticatedAccount.require().id();
        Lesson l = get(lessons, id, "Leçon");
        Course c = l.getCourse();
        access.require(access.canOpen(me, c));
        LessonProgress p = progress.findByAccountIdAndLessonId(me, id).orElseGet(() -> {
            LessonProgress n = new LessonProgress();
            n.setAccountId(me);
            n.setLesson(l);
            return n;
        });
        p.setTimeSpentSeconds(p.getTimeSpentSeconds() + Math.max(0, seconds));
        if (completed && !p.isCompleted()) {
            p.setCompleted(true);
            p.setCompletedAt(Instant.now());
            event(me, c.getProduct(), "LESSON_DONE", l.getId(), l.getTitle(), null);
        }
        progress.saveAndFlush(p);
        int percent = percent(me, c);
        if (percent == 100) {
            enrolments.findByAccountIdAndCourseId(me, c.getId()).filter(e -> e.getCompletedAt() == null).ifPresent(e -> {
                e.setCompletedAt(Instant.now());
                event(me, c.getProduct(), "COURSE_DONE", c.getId(), c.getTitle(), null);
            });
        }
        return Map.of("percentDone", percent);
    }

    @GetMapping("/{product}/quizzes")
    public List<QuizRow> standaloneQuizzes(@PathVariable Product product) {
        UUID me = me();
        return quizzes.findByProductAndPublishedTrueAndCourseIsNullOrderByTitle(product).stream().filter(q -> q.getEstablishmentId() == null
                || access.schools(me).contains(q.getEstablishmentId())).map(q -> new QuizRow(q.getId(), q.getTitle(), q.getType(),
                q.getDurationMinutes(), q.getMaxAttempts(), me == null ? 0 : attempts.countByQuizIdAndAccountId(q.getId(), me))).toList();
    }

    @Operation(summary = "Commencer un questionnaire (chronométré s'il a une durée)")
    @PostMapping("/quizzes/{id}/attempts")
    public QuizEngine.Started start(@PathVariable UUID id) {
        UUID me = AuthenticatedAccount.require().id();
        Quiz q = get(quizzes, id, "Questionnaire");
        access.require(access.canUse(me, q));
        return engine.start(q, me);
    }

    @PostMapping("/attempts/{id}/submit")
    public QuizEngine.Result submit(@PathVariable UUID id, @RequestBody List<QuizEngine.AnswerInput> answers) {
        Attempt a = get(attempts, id, "Essai");
        if (!a.getAccountId().equals(AuthenticatedAccount.require().id())) {
            throw new ForbiddenException("Cet essai n'est pas le vôtre.");
        }
        return engine.submit(a, answers == null ? List.of() : answers);
    }

    @GetMapping("/me/courses")
    public List<CourseProgress> myCourses() {
        UUID me = AuthenticatedAccount.require().id();
        return enrolments.findByAccountIdOrderByLastAccessAtDesc(me).stream().map(e -> new CourseProgress(e.getCourse().getId(),
                e.getCourse().getTitle(), e.getCourse().getProduct(), percent(me, e.getCourse()), e.getLastAccessAt(), e.getCompletedAt())).toList();
    }

    @Operation(summary = "Historique de progression unique, tous produits NECE confondus")
    @GetMapping("/me/history")
    public List<HistoryLine> history() {
        return events.findTop200ByAccountIdOrderByCreatedAtDesc(AuthenticatedAccount.require().id()).stream()
                .map(e -> new HistoryLine(e.getCreatedAt(), e.getProduct(), e.getKind(), e.getLabel(), e.getScorePercent())).toList();
    }

    @GetMapping("/me/attempts")
    public List<AttemptRow> myAttempts() {
        return attempts.findByAccountIdAndSubmittedAtIsNotNullOrderByStartedAtDesc(AuthenticatedAccount.require().id()).stream()
                .map(a -> new AttemptRow(a.getId(), a.getQuiz().getTitle(), a.getQuiz().getProduct(), a.getSubmittedAt(), a.getScore(),
                        a.getMaxScore(), a.isPassed(), a.getBreakdown(), a.isAwaitingGrading(), a.getFeedback())).toList();
    }

    void event(UUID account, Product product, String kind, UUID ref, String label, Double score) {
        ProgressEvent e = new ProgressEvent();
        e.setAccountId(account);
        e.setProduct(product);
        e.setKind(kind);
        e.setRefId(ref);
        e.setLabel(label);
        e.setScorePercent(score);
        events.save(e);
    }

    private Course visible(Course c) {
        if (!c.isPublished() && !Objects.equals(c.getAuthorId(), me())) {
            throw new BadRequestException("Ce cours n'est pas publié.");
        }
        if (c.getEstablishmentId() != null && !access.schools(me()).contains(c.getEstablishmentId())) {
            throw new ForbiddenException("Cours réservé aux élèves de l'établissement.");
        }
        return c;
    }

    private int percent(UUID me, Course c) {
        int total = c.getLessons().size();
        if (me == null || total == 0) {
            return 0;
        }
        return (int) (progress.countByAccountIdAndLessonCourseIdAndCompletedTrue(me, c.getId()) * 100 / total);
    }

    private CourseCard card(Course c, UUID me) {
        return new CourseCard(c.getId(), c.getProduct(), c.getTitle(), c.getDescription(), c.getSubject() == null ? null : c.getSubject().getName(),
                c.getLevel() == null ? null : c.getLevel().getName(), c.getLanguageCode(), c.getCoverImageUrl(), c.isFree(), access.canOpen(me, c),
                c.getLessons().size());
    }
}

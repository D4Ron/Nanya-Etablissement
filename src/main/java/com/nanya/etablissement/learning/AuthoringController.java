package com.nanya.etablissement.learning;

import com.nanya.etablissement.academics.TeacherScope;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.learning.LearningRepos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;
import static com.nanya.etablissement.core.common.Lookup.optional;

/**
 * Writing content. NECE editors (platform role CONTENT_EDITOR) write the public catalogue;
 * a school's teachers write courses for their own pupils (with X-Establishment, Learning module on).
 */
@Tag(name = "NECE — rédaction des contenus")
@RestController
@RequestMapping("/api/learning/authoring")
@RequiredArgsConstructor
@Transactional
public class AuthoringController {

    private final Subjects subjects;
    private final Levels levels;
    private final Courses courses;
    private final Lessons lessons;
    private final Quizzes quizzes;
    private final Questions questions;
    private final Attempts attempts;
    private final QuizEngine engine;

    public record SubjectRequest(@NotBlank String code, @NotBlank String name, String color, String icon) {
    }

    public record LevelRequest(@NotNull Product product, @NotBlank String code, @NotBlank String name, int position) {
    }

    public record CourseRequest(@NotNull Product product, UUID subjectId, UUID levelId, @NotBlank String title, String description,
                                String coverImageUrl, String languageCode, boolean free) {
    }

    public record LessonRequest(@NotBlank String title, String summary, String content, String videoUrl, String audioUrl,
                                Integer durationMinutes, Integer position) {
    }

    public record ExerciseRequest(@NotBlank String title, String statement, String hint, String solution, Difficulty difficulty) {
    }

    public record ResourceRequest(@NotBlank String title, String description, ResourceType type, @NotBlank String url) {
    }

    public record QuizRequest(UUID courseId, @NotNull Product product, @NotBlank String title, String instructions, QuizType type,
                              Integer durationMinutes, Integer maxAttempts, Instant availableFrom, Instant dueAt, Integer passPercent,
                              String drawTopic, Integer drawCount, boolean certifying) {
    }

    public record ChoiceRequest(@NotBlank String text, boolean correct, String dimension) {
    }

    public record QuestionRequest(@NotBlank String text, QuestionType type, Double points, String topic, String expectedAnswer,
                                  String explanation, String audioUrl, List<ChoiceRequest> choices) {
    }

    public record Created(UUID id) {
    }

    public record GradeRequest(@NotNull Map<UUID, Double> points, @Size(max = 2000) String feedback) {
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    public Created subject(@Valid @RequestBody SubjectRequest r) {
        requireEditor();
        LearningSubject s = subjects.findByCode(r.code()).orElseGet(LearningSubject::new);
        s.setCode(r.code());
        s.setName(r.name());
        s.setColor(r.color());
        s.setIcon(r.icon());
        return new Created(subjects.save(s).getId());
    }

    @PostMapping("/levels")
    @ResponseStatus(HttpStatus.CREATED)
    public Created level(@Valid @RequestBody LevelRequest r) {
        requireEditor();
        LearningLevel l = new LearningLevel();
        l.setProduct(r.product());
        l.setCode(r.code());
        l.setName(r.name());
        l.setPosition(r.position());
        return new Created(levels.save(l).getId());
    }

    @GetMapping("/courses")
    public List<LearnerController.Option> mine() {
        return courses.findByAuthorIdOrderByTitle(AuthenticatedAccount.require().id()).stream()
                .map(c -> new LearnerController.Option(c.getId(), c.getProduct().name(), c.getTitle())).toList();
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public Created course(@Valid @RequestBody CourseRequest r) {
        UUID school = schoolOrEditor();
        Course c = new Course();
        c.setEstablishmentId(school);
        c.setAuthorId(AuthenticatedAccount.require().id());
        apply(c, r);
        return new Created(courses.save(c).getId());
    }

    @PutMapping("/courses/{id}")
    public Created updateCourse(@PathVariable UUID id, @Valid @RequestBody CourseRequest r) {
        Course c = editable(get(courses, id, "Cours"));
        apply(c, r);
        return new Created(c.getId());
    }

    @Operation(summary = "Publier ou retirer un cours")
    @PostMapping("/courses/{id}/publish")
    public Created publish(@PathVariable UUID id, @RequestParam(defaultValue = "true") boolean published) {
        Course c = editable(get(courses, id, "Cours"));
        if (published && c.getLessons().isEmpty()) {
            throw new BadRequestException("Ajoutez au moins une leçon avant de publier.");
        }
        c.setPublished(published);
        return new Created(c.getId());
    }

    @PostMapping("/courses/{id}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    public Created lesson(@PathVariable UUID id, @Valid @RequestBody LessonRequest r) {
        Course c = editable(get(courses, id, "Cours"));
        Lesson l = new Lesson();
        l.setCourse(c);
        l.setTitle(r.title());
        l.setSummary(r.summary());
        l.setContent(r.content());
        l.setVideoUrl(r.videoUrl());
        l.setAudioUrl(r.audioUrl());
        l.setDurationMinutes(r.durationMinutes());
        l.setPosition(r.position() == null ? c.getLessons().size() + 1 : r.position());
        c.getLessons().add(l);
        return new Created(lessons.save(l).getId());
    }

    @PostMapping("/lessons/{id}/exercises")
    @ResponseStatus(HttpStatus.CREATED)
    public Created exercise(@PathVariable UUID id, @Valid @RequestBody ExerciseRequest r) {
        Lesson l = get(lessons, id, "Leçon");
        editable(l.getCourse());
        Exercise e = new Exercise();
        e.setLesson(l);
        e.setTitle(r.title());
        e.setStatement(r.statement());
        e.setHint(r.hint());
        e.setSolution(r.solution());
        e.setDifficulty(r.difficulty() == null ? Difficulty.MEDIUM : r.difficulty());
        l.getExercises().add(e);
        lessons.flush();
        return new Created(e.getId());
    }

    @PostMapping("/courses/{id}/resources")
    @ResponseStatus(HttpStatus.CREATED)
    public Created resource(@PathVariable UUID id, @Valid @RequestBody ResourceRequest r) {
        Course c = editable(get(courses, id, "Cours"));
        LearningResource res = new LearningResource();
        res.setCourse(c);
        res.setTitle(r.title());
        res.setDescription(r.description());
        res.setType(r.type() == null ? ResourceType.LINK : r.type());
        res.setUrl(r.url());
        c.getResources().add(res);
        courses.flush();
        return new Created(res.getId());
    }

    @PostMapping("/quizzes")
    @ResponseStatus(HttpStatus.CREATED)
    public Created quiz(@Valid @RequestBody QuizRequest r) {
        Course course = optional(courses, r.courseId(), "Cours");
        UUID school;
        if (course != null) {
            editable(course);
            school = course.getEstablishmentId();
        } else {
            school = schoolOrEditor();
        }
        Quiz q = new Quiz();
        q.setCourse(course);
        q.setProduct(course != null ? course.getProduct() : r.product());
        q.setEstablishmentId(school);
        q.setAuthorId(AuthenticatedAccount.require().id());
        q.setTitle(r.title());
        q.setInstructions(r.instructions());
        q.setType(r.type() == null ? QuizType.QUIZ : r.type());
        q.setDurationMinutes(r.durationMinutes());
        q.setMaxAttempts(r.maxAttempts());
        q.setAvailableFrom(r.availableFrom());
        q.setDueAt(r.dueAt());
        q.setPassPercent(r.passPercent() == null ? 50 : r.passPercent());
        q.setDrawTopic(r.drawTopic());
        q.setDrawCount(r.drawCount());
        q.setCertifying(r.certifying());
        return new Created(quizzes.save(q).getId());
    }

    @PostMapping("/quizzes/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public Created question(@PathVariable UUID id, @Valid @RequestBody QuestionRequest r) {
        Quiz quiz = get(quizzes, id, "Questionnaire");
        editable(quiz);
        Question q = build(r, quiz.getProduct());
        q.setQuiz(quiz);
        q.setPosition(quiz.getQuestions().size() + 1);
        quiz.getQuestions().add(q);
        return new Created(questions.save(q).getId());
    }

    @Operation(summary = "Ajouter une question à la banque (tirée au hasard par les examens blancs)")
    @PostMapping("/bank/{product}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public Created bankQuestion(@PathVariable Product product, @Valid @RequestBody QuestionRequest r) {
        requireEditor();
        if (r.topic() == null || r.topic().isBlank()) {
            throw new BadRequestException("Une question de la banque a besoin d'un thème.");
        }
        return new Created(questions.save(build(r, product)).getId());
    }

    @GetMapping("/bank/{product}/topics")
    public List<String> topics(@PathVariable Product product) {
        return questions.topics(product);
    }

    @PostMapping("/quizzes/{id}/publish")
    public Created publishQuiz(@PathVariable UUID id, @RequestParam(defaultValue = "true") boolean published) {
        Quiz q = get(quizzes, id, "Questionnaire");
        editable(q);
        if (published && q.getQuestions().isEmpty() && q.getDrawTopic() == null) {
            throw new BadRequestException("Ajoutez des questions avant de publier.");
        }
        q.setPublished(published);
        return new Created(q.getId());
    }

    @Operation(summary = "Copies à corriger (réponses libres) d'un questionnaire")
    @GetMapping("/quizzes/{id}/to-grade")
    public List<QuizEngine.ToGrade> toGrade(@PathVariable UUID id) {
        Quiz quiz = get(quizzes, id, "Questionnaire");
        editable(quiz);
        return engine.toGrade(quiz);
    }

    @Operation(summary = "Corriger une copie : points par réponse libre, commentaire")
    @PostMapping("/attempts/{id}/grade")
    public QuizEngine.Result grade(@PathVariable UUID id, @Valid @RequestBody GradeRequest r) {
        Attempt a = get(attempts, id, "Copie");
        editable(a.getQuiz());
        return engine.grade(a, r.points(), r.feedback(), AuthenticatedAccount.require().id());
    }

    private Question build(QuestionRequest r, Product product) {
        Question q = new Question();
        q.setProduct(product);
        q.setText(r.text());
        q.setType(r.type() == null ? QuestionType.SINGLE_CHOICE : r.type());
        q.setPoints(r.points() == null ? 1.0 : r.points());
        q.setTopic(r.topic());
        q.setExpectedAnswer(r.expectedAnswer());
        q.setExplanation(r.explanation());
        q.setAudioUrl(r.audioUrl());
        List<ChoiceRequest> list = r.choices() == null ? List.of() : r.choices();
        boolean free = q.getType() == QuestionType.SHORT_ANSWER || q.getType() == QuestionType.OPEN;
        if (!free && list.size() < 2) {
            throw new BadRequestException("Il faut au moins deux réponses possibles.");
        }
        if (q.getType() == QuestionType.SHORT_ANSWER && (r.expectedAnswer() == null || r.expectedAnswer().isBlank())) {
            throw new BadRequestException("Indiquez la réponse attendue.");
        }
        for (ChoiceRequest cr : list) {
            Choice c = new Choice();
            c.setQuestion(q);
            c.setText(cr.text());
            c.setCorrect(cr.correct());
            c.setDimension(cr.dimension());
            q.getChoices().add(c);
        }
        return q;
    }

    private void apply(Course c, CourseRequest r) {
        c.setProduct(r.product());
        c.setSubject(optional(subjects, r.subjectId(), "Matière"));
        c.setLevel(optional(levels, r.levelId(), "Niveau"));
        c.setTitle(r.title());
        c.setDescription(r.description());
        c.setCoverImageUrl(r.coverImageUrl());
        c.setLanguageCode(r.languageCode());
        c.setFree(r.free());
    }

    static boolean editor() {
        return TeacherScope.can("ROLE_CONTENT_EDITOR") || TeacherScope.can("ROLE_SUPER_ADMIN");
    }

    private void requireEditor() {
        if (!editor()) {
            throw new ForbiddenException("Réservé à l'équipe éditoriale NECE.");
        }
    }

    /** The establishment for a school course, or null for the public catalogue (editors only). */
    private UUID schoolOrEditor() {
        var tenant = TenantContext.current();
        if (tenant.isPresent()) {
            if (!tenant.get().modules().contains(ModuleKey.LEARNING)) {
                throw new ForbiddenException("Le module « Contenus pédagogiques » n'est pas activé pour cet établissement.");
            }
            if (!TeacherScope.can("grades.enter") && !TeacherScope.can("curriculum.manage")) {
                throw new ForbiddenException("Réservé aux enseignants de l'établissement.");
            }
            return tenant.get().id();
        }
        requireEditor();
        return null;
    }

    private Course editable(Course c) {
        if (!editor() && !Objects.equals(c.getAuthorId(), AuthenticatedAccount.require().id())) {
            throw new ForbiddenException("Vous n'êtes pas l'auteur de ce cours.");
        }
        return c;
    }

    private void editable(Quiz q) {
        if (!editor() && !Objects.equals(q.getAuthorId(), AuthenticatedAccount.require().id())) {
            throw new ForbiddenException("Vous n'êtes pas l'auteur de ce questionnaire.");
        }
    }
}

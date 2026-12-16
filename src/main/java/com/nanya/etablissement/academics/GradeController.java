package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.Repos.*;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.Periods;
import com.nanya.etablissement.school.Repositories.Students;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

/** Assessments and marks. Publishing texts each family the mark with the class statistics. */
@Tag(name = "Évaluations et notes")
@RestController
@RequestMapping("/api/academics")
@RequiresModule(ModuleKey.ACADEMICS)
@RequiredArgsConstructor
@Transactional
public class GradeController {

    private final Assessments assessments;
    private final Grades grades;
    private final Assignments assignments;
    private final Periods periods;
    private final Students students;
    private final TeacherScope scope;
    private final FamilyNotifier families;

    public record AssessmentRequest(@NotNull UUID assignmentId, @NotNull UUID periodId, @NotBlank String title, AssessmentType type,
                                    LocalDate heldOn, BigDecimal maxScore, BigDecimal weight) {
    }

    public record AssessmentDto(UUID id, UUID assignmentId, String subject, UUID periodId, String period, String title, AssessmentType type,
                                LocalDate heldOn, BigDecimal maxScore, BigDecimal weight, Instant publishedAt) {
        static AssessmentDto from(Assessment a) {
            return new AssessmentDto(a.getId(), a.getAssignment().getId(), a.getAssignment().getSubject().getName(), a.getPeriod().getId(),
                    a.getPeriod().getName(), a.getTitle(), a.getType(), a.getHeldOn(), a.getMaxScore(), a.getWeight(), a.getPublishedAt());
        }
    }

    public record GradeInput(@NotNull UUID studentId, BigDecimal score, boolean absent, String comment) {
    }

    public record GradeDto(UUID studentId, String student, BigDecimal score, boolean absent, String comment) {
    }

    public record Statistics(BigDecimal min, BigDecimal max, BigDecimal mean, int count) {
    }

    public record PublishResult(int familiesTexted, Statistics statistics) {
    }

    @GetMapping("/classes/{classId}/assessments")
    public List<AssessmentDto> list(@PathVariable UUID classId) {
        return assessments.findByAssignmentSchoolClassIdOrderByHeldOnDesc(classId).stream().map(AssessmentDto::from).toList();
    }

    @PostMapping("/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('grades.enter')")
    public AssessmentDto create(@Valid @RequestBody AssessmentRequest request) {
        TeachingAssignment assignment = get(assignments, request.assignmentId(), "Cours");
        scope.requireTeaches(assignment);
        Assessment a = new Assessment();
        a.setAssignment(assignment);
        a.setPeriod(get(periods, request.periodId(), "Période"));
        a.setTitle(request.title());
        a.setType(request.type() == null ? AssessmentType.EXAM : request.type());
        a.setHeldOn(request.heldOn() == null ? LocalDate.now() : request.heldOn());
        a.setMaxScore(request.maxScore() == null ? BigDecimal.valueOf(20) : request.maxScore());
        a.setWeight(request.weight() == null ? BigDecimal.ONE : request.weight());
        return AssessmentDto.from(assessments.save(a));
    }

    @GetMapping("/assessments/{id}/grades")
    @PreAuthorize("hasAuthority('grades.enter') or hasAuthority('grades.view')")
    public List<GradeDto> grades(@PathVariable UUID id) {
        Assessment a = get(assessments, id, "Évaluation");
        if (!TeacherScope.can(AcademicsPermissions.GRADES_VIEW)) {
            scope.requireTeaches(a.getAssignment());
        }
        return grades.findByAssessmentId(id).stream()
                .map(g -> new GradeDto(g.getStudent().getId(), g.getStudent().fullName(), g.getScore(), g.isAbsent(), g.getComment())).toList();
    }

    @Operation(summary = "Saisir les notes (toute la classe d'un coup). Une note publiée ne change plus sans la direction.")
    @PutMapping("/assessments/{id}/grades")
    @PreAuthorize("hasAuthority('grades.enter')")
    public List<GradeDto> enter(@PathVariable UUID id, @Valid @RequestBody List<GradeInput> input) {
        Assessment a = get(assessments, id, "Évaluation");
        scope.requireTeaches(a.getAssignment());
        if (a.getPublishedAt() != null && !TeacherScope.can(AcademicsPermissions.GRADES_PUBLISH)) {
            throw new BadRequestException("Notes déjà publiées : demandez une correction à la direction des études.");
        }
        for (GradeInput in : input) {
            if (in.score() != null && (in.score().signum() < 0 || in.score().compareTo(a.getMaxScore()) > 0)) {
                throw new BadRequestException("Note hors barème (0 à " + a.getMaxScore() + ")");
            }
            Grade g = grades.findByAssessmentIdAndStudentId(id, in.studentId()).orElseGet(Grade::new);
            g.setAssessment(a);
            g.setStudent(get(students, in.studentId(), "Élève"));
            g.setScore(in.absent() ? null : in.score());
            g.setAbsent(in.absent());
            g.setComment(in.comment());
            grades.save(g);
        }
        return grades(id);
    }

    @Operation(summary = "Publier : les familles voient la note et reçoivent un SMS avec les statistiques de la classe")
    @PostMapping("/assessments/{id}/publish")
    @PreAuthorize("hasAuthority('grades.publish')")
    public PublishResult publish(@PathVariable UUID id) {
        Assessment a = get(assessments, id, "Évaluation");
        List<Grade> list = grades.findByAssessmentId(id);
        List<BigDecimal> scores = list.stream().map(Grade::getScore).filter(Objects::nonNull).toList();
        Statistics stats = new Statistics(scores.stream().min(BigDecimal::compareTo).orElse(null),
                scores.stream().max(BigDecimal::compareTo).orElse(null), GradeBook.mean(scores), scores.size());
        int texted = 0;
        if (a.getPublishedAt() == null) {
            a.setPublishedAt(Instant.now());
            for (Grade g : list) {
                String mark = g.isAbsent() || g.getScore() == null ? "absent(e)" : g.getScore().stripTrailingZeros().toPlainString() + "/" + a.getMaxScore().stripTrailingZeros().toPlainString();
                texted += families.notify(g.getStudent(), "Nanya : " + g.getStudent().getFirstName() + ", " + a.getAssignment().getSubject().getName()
                        + " (" + a.getTitle() + ") : " + mark + ". Classe : moy. " + com.nanya.etablissement.core.pdf.Pdf.num(stats.mean())
                        + ", min " + com.nanya.etablissement.core.pdf.Pdf.num(stats.min()) + ", max " + com.nanya.etablissement.core.pdf.Pdf.num(stats.max()) + ".", "grade");
            }
        }
        return new PublishResult(texted, stats);
    }
}

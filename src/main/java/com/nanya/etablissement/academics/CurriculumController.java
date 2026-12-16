package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.Repos.*;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.Repositories.Classes;
import com.nanya.etablissement.school.Repositories.Levels;
import com.nanya.etablissement.school.Repositories.Staff;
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
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;
import static com.nanya.etablissement.core.common.Lookup.optional;

@Tag(name = "Matières et programmes")
@RestController
@RequestMapping("/api/academics")
@RequiresModule(ModuleKey.ACADEMICS)
@RequiredArgsConstructor
@Transactional
public class CurriculumController {

    private final Subjects subjects;
    private final Curriculum curriculum;
    private final Assignments assignments;
    private final Levels levels;
    private final Classes classes;
    private final Staff staff;
    private final TeacherScope scope;

    public record SubjectDto(UUID id, String name, String code) {
    }

    public record SubjectRequest(@NotBlank String name, String code) {
    }

    public record EntryDto(UUID id, UUID subjectId, String subject, BigDecimal coefficient, Integer credits, BigDecimal weeklyHours, UUID teachingUnitId) {
        static EntryDto from(CurriculumEntry e) {
            return new EntryDto(e.getId(), e.getSubject().getId(), e.getSubject().getName(), e.getCoefficient(), e.getCredits(),
                    e.getWeeklyHours(), e.getTeachingUnitId());
        }
    }

    public record EntryRequest(@NotNull UUID subjectId, BigDecimal coefficient, Integer credits, BigDecimal weeklyHours, UUID teachingUnitId) {
    }

    public record AssignmentDto(UUID id, UUID classId, String className, UUID subjectId, String subject, UUID teacherId, String teacher,
                                BigDecimal weeklyHours) {
        static AssignmentDto from(TeachingAssignment a) {
            return new AssignmentDto(a.getId(), a.getSchoolClass().getId(), a.getSchoolClass().getName(), a.getSubject().getId(),
                    a.getSubject().getName(), a.getTeacher() == null ? null : a.getTeacher().getId(),
                    a.getTeacher() == null ? null : a.getTeacher().getAccount().getName(), a.getWeeklyHours());
        }
    }

    public record AssignmentRequest(@NotNull UUID subjectId, UUID teacherId, BigDecimal weeklyHours) {
    }

    @GetMapping("/subjects")
    public List<SubjectDto> subjects() {
        return subjects.findAllByOrderByName().stream().map(s -> new SubjectDto(s.getId(), s.getName(), s.getCode())).toList();
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('curriculum.manage')")
    public SubjectDto createSubject(@Valid @RequestBody SubjectRequest request) {
        Subject s = new Subject();
        s.setName(request.name().trim());
        s.setCode(request.code());
        s = subjects.save(s);
        return new SubjectDto(s.getId(), s.getName(), s.getCode());
    }

    @GetMapping("/levels/{levelId}/curriculum")
    public List<EntryDto> curriculum(@PathVariable UUID levelId) {
        return curriculum.findByLevelId(levelId).stream().map(EntryDto::from).toList();
    }

    /** Adds or updates a subject of the level's programme, with its coefficient (and credits in LMD). */
    @PutMapping("/levels/{levelId}/curriculum")
    @PreAuthorize("hasAuthority('curriculum.manage')")
    public EntryDto setEntry(@PathVariable UUID levelId, @Valid @RequestBody EntryRequest request) {
        if (request.coefficient() != null && request.coefficient().signum() <= 0) {
            throw new BadRequestException("Le coefficient doit être positif.");
        }
        CurriculumEntry e = curriculum.findByLevelIdAndSubjectId(levelId, request.subjectId()).orElseGet(CurriculumEntry::new);
        e.setLevel(get(levels, levelId, "Niveau"));
        e.setSubject(get(subjects, request.subjectId(), "Matière"));
        e.setCoefficient(request.coefficient() == null ? BigDecimal.ONE : request.coefficient());
        e.setCredits(request.credits());
        e.setWeeklyHours(request.weeklyHours());
        e.setTeachingUnitId(request.teachingUnitId());
        return EntryDto.from(curriculum.save(e));
    }

    @GetMapping("/classes/{classId}/assignments")
    public List<AssignmentDto> assignments(@PathVariable UUID classId) {
        return assignments.findBySchoolClassId(classId).stream().map(AssignmentDto::from).toList();
    }

    @PutMapping("/classes/{classId}/assignments")
    @PreAuthorize("hasAuthority('curriculum.manage')")
    public AssignmentDto assign(@PathVariable UUID classId, @Valid @RequestBody AssignmentRequest request) {
        TeachingAssignment a = assignments.findBySchoolClassIdAndSubjectId(classId, request.subjectId()).orElseGet(TeachingAssignment::new);
        a.setSchoolClass(get(classes, classId, "Classe"));
        a.setSubject(get(subjects, request.subjectId(), "Matière"));
        a.setTeacher(optional(staff, request.teacherId(), "Enseignant"));
        a.setWeeklyHours(request.weeklyHours());
        return AssignmentDto.from(assignments.save(a));
    }

    /** The courses of the signed-in teacher. */
    @GetMapping("/my-assignments")
    public List<AssignmentDto> mine() {
        return scope.me().map(p -> assignments.findByTeacherId(p.getId()).stream().map(AssignmentDto::from).toList()).orElse(List.of());
    }
}

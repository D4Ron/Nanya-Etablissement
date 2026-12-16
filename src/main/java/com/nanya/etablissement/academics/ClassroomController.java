package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.Repos.*;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.Classes;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;
import static com.nanya.etablissement.core.common.Lookup.optional;

/** Roll call (families texted for absences), lesson log and homework, preschool skills. */
@Tag(name = "Appel, cahier de textes, compétences")
@RestController
@RequestMapping("/api/academics")
@RequiresModule(ModuleKey.ACADEMICS)
@RequiredArgsConstructor
@Transactional
public class ClassroomController {

    private final Attendance attendance;
    private final Lessons lessons;
    private final Skills skills;
    private final Slots slots;
    private final Assignments assignments;
    private final Classes classes;
    private final Students students;
    private final com.nanya.etablissement.school.Repositories.Periods periods;
    private final FamilyNotifier families;
    private final TeacherScope scope;

    public record Mark(@NotNull UUID studentId, @NotNull AttendanceStatus status, Integer minutesLate, String reason) {
    }

    public record RollCall(@NotNull UUID classId, UUID slotId, LocalDate date, @NotNull @Valid List<Mark> marks) {
    }

    public record RollCallResult(int recorded, int familiesTexted) {
    }

    public record AttendanceDto(UUID id, UUID studentId, String student, LocalDate date, AttendanceStatus status, Integer minutesLate,
                                String reason, boolean justified) {
        static AttendanceDto from(AttendanceRecord r) {
            return new AttendanceDto(r.getId(), r.getStudent().getId(), r.getStudent().fullName(), r.getDate(), r.getStatus(),
                    r.getMinutesLate(), r.getReason(), r.isJustified());
        }
    }

    public record LessonRequest(@NotNull UUID assignmentId, LocalDate taughtOn, @NotBlank String title, String content, String homework,
                                LocalDate homeworkDueOn) {
    }

    public record LessonDto(UUID id, String subject, LocalDate taughtOn, String title, String content, String homework, LocalDate homeworkDueOn) {
        static LessonDto from(LessonLog l) {
            return new LessonDto(l.getId(), l.getAssignment().getSubject().getName(), l.getTaughtOn(), l.getTitle(), l.getContent(),
                    l.getHomework(), l.getHomeworkDueOn());
        }
    }

    public record SkillRequest(@NotNull UUID studentId, @NotNull UUID periodId, @NotNull SkillDomain domain, @NotBlank String skill,
                               @NotNull SkillLevel level, String comment) {
    }

    public record SkillDto(UUID id, SkillDomain domain, String skill, SkillLevel level, String comment) {
    }

    @Operation(summary = "Faire l'appel : les familles des absents et retardataires reçoivent un SMS")
    @PostMapping("/attendance")
    @PreAuthorize("hasAuthority('attendance.record')")
    public RollCallResult rollCall(@Valid @RequestBody RollCall request) {
        SchoolClass schoolClass = get(classes, request.classId(), "Classe");
        TimetableSlot slot = optional(slots, request.slotId(), "Créneau");
        if (slot != null) {
            scope.requireTeaches(slot.getAssignment());
        } else if (!TeacherScope.can(AcademicsPermissions.GRADES_VIEW)) {
            boolean teachesClass = scope.me().map(p -> assignments.findByTeacherId(p.getId()).stream()
                    .anyMatch(a -> a.getSchoolClass().getId().equals(schoolClass.getId()))).orElse(false);
            if (!teachesClass) {
                throw new com.nanya.etablissement.core.common.ForbiddenException("Vous n'enseignez pas dans cette classe.");
            }
        }
        LocalDate date = request.date() == null ? LocalDate.now() : request.date();
        int texted = 0;
        for (Mark mark : request.marks()) {
            Student student = get(students, mark.studentId(), "Élève");
            AttendanceRecord r = (slot == null ? attendance.findByStudentIdAndDateAndSlotIsNull(student.getId(), date)
                    : attendance.findByStudentIdAndDateAndSlotId(student.getId(), date, slot.getId())).orElseGet(AttendanceRecord::new);
            boolean news = r.getId() == null || r.getStatus() != mark.status();
            r.setStudent(student);
            r.setSchoolClass(schoolClass);
            r.setSlot(slot);
            r.setDate(date);
            r.setStatus(mark.status());
            r.setMinutesLate(mark.minutesLate());
            r.setReason(mark.reason());
            r.setRecordedBy(AuthenticatedAccount.require().id());
            attendance.save(r);
            if (news && (mark.status() == AttendanceStatus.ABSENT || mark.status() == AttendanceStatus.LATE)) {
                String what = mark.status() == AttendanceStatus.ABSENT ? "absent(e)" : "en retard" + (mark.minutesLate() == null ? "" : " de " + mark.minutesLate() + " min");
                String course = slot == null ? "" : " au cours de " + slot.getAssignment().getSubject().getName();
                texted += families.notify(student, "Nanya : " + student.getFirstName() + " est " + what + course + " le " + date + ".", "attendance");
            }
        }
        return new RollCallResult(request.marks().size(), texted);
    }

    @GetMapping("/classes/{classId}/attendance")
    @PreAuthorize("hasAuthority('attendance.view') or hasAuthority('attendance.record')")
    public List<AttendanceDto> classDay(@PathVariable UUID classId, @RequestParam(required = false) LocalDate date) {
        return attendance.findBySchoolClassIdAndDate(classId, date == null ? LocalDate.now() : date).stream().map(AttendanceDto::from).toList();
    }

    @PostMapping("/attendance/{id}/justify")
    @PreAuthorize("hasAuthority('attendance.view')")
    public AttendanceDto justify(@PathVariable UUID id, @RequestParam(required = false) String reason) {
        AttendanceRecord r = get(attendance, id, "Absence");
        r.setJustified(true);
        r.setStatus(r.getStatus() == AttendanceStatus.ABSENT ? AttendanceStatus.EXCUSED : r.getStatus());
        if (reason != null) {
            r.setReason(reason);
        }
        return AttendanceDto.from(r);
    }

    @PostMapping("/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('attendance.record')")
    public LessonDto log(@Valid @RequestBody LessonRequest request) {
        TeachingAssignment a = get(assignments, request.assignmentId(), "Cours");
        scope.requireTeaches(a);
        LessonLog l = new LessonLog();
        l.setAssignment(a);
        l.setTaughtOn(request.taughtOn() == null ? LocalDate.now() : request.taughtOn());
        l.setTitle(request.title());
        l.setContent(request.content());
        l.setHomework(request.homework());
        l.setHomeworkDueOn(request.homeworkDueOn());
        l.setAuthorId(AuthenticatedAccount.require().id());
        return LessonDto.from(lessons.save(l));
    }

    @GetMapping("/assignments/{assignmentId}/lessons")
    public List<LessonDto> lessons(@PathVariable UUID assignmentId) {
        return lessons.findByAssignmentIdOrderByTaughtOnDesc(assignmentId).stream().map(LessonDto::from).toList();
    }

    @PostMapping("/skills")
    @RequiresModule(ModuleKey.PRESCHOOL)
    @PreAuthorize("hasAuthority('attendance.record')")
    public SkillDto recordSkill(@Valid @RequestBody SkillRequest request) {
        SkillRecord r = new SkillRecord();
        r.setStudent(get(students, request.studentId(), "Élève"));
        r.setPeriod(get(periods, request.periodId(), "Période"));
        r.setDomain(request.domain());
        r.setSkill(request.skill());
        r.setLevel(request.level());
        r.setComment(request.comment());
        r.setRecordedBy(AuthenticatedAccount.require().id());
        r = skills.save(r);
        return new SkillDto(r.getId(), r.getDomain(), r.getSkill(), r.getLevel(), r.getComment());
    }

    @GetMapping("/students/{studentId}/skills")
    @RequiresModule(ModuleKey.PRESCHOOL)
    @PreAuthorize("hasAuthority('attendance.record') or hasAuthority('grades.view')")
    public List<SkillDto> skills(@PathVariable UUID studentId, @RequestParam UUID periodId) {
        return skills.findByStudentIdAndPeriodIdOrderByDomainAscSkillAsc(studentId, periodId).stream()
                .map(r -> new SkillDto(r.getId(), r.getDomain(), r.getSkill(), r.getLevel(), r.getComment())).toList();
    }
}

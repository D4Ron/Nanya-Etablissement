package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.Repos.*;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.Repositories.Rooms;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;
import static com.nanya.etablissement.core.common.Lookup.optional;

/** Timetable with clash detection (class, teacher, room) and teacher presence per lecture. */
@Tag(name = "Emploi du temps et présence des enseignants")
@RestController
@RequestMapping("/api/academics")
@RequiresModule(ModuleKey.ACADEMICS)
@RequiredArgsConstructor
@Transactional
public class TimetableController {

    private final Slots slots;
    private final Assignments assignments;
    private final Rooms rooms;
    private final LectureChecks checks;
    private final TeacherScope scope;

    public record SlotDto(UUID id, UUID assignmentId, String subject, String className, String teacher, UUID roomId, String room,
                          int weekday, LocalTime startsAt, LocalTime endsAt) {
        static SlotDto from(TimetableSlot s) {
            TeachingAssignment a = s.getAssignment();
            return new SlotDto(s.getId(), a.getId(), a.getSubject().getName(), a.getSchoolClass().getName(),
                    a.getTeacher() == null ? null : a.getTeacher().getAccount().getName(), s.getRoom() == null ? null : s.getRoom().getId(),
                    s.getRoom() == null ? null : s.getRoom().getName(), s.getWeekday(), s.getStartsAt(), s.getEndsAt());
        }
    }

    public record SlotRequest(@NotNull UUID assignmentId, UUID roomId, @Min(1) @Max(7) int weekday, @NotNull LocalTime startsAt,
                              @NotNull LocalTime endsAt) {
    }

    public record CheckRequest(@NotNull UUID slotId, LocalDate date, @NotNull AttendanceStatus status, LocalTime arrivedAt) {
    }

    public record CheckDto(UUID id, UUID slotId, String teacher, LocalDate date, AttendanceStatus status, LocalTime arrivedAt) {
    }

    public record HoursRow(UUID teacherId, String teacher, long lectures, long absent, double hoursTaught) {
    }

    @GetMapping("/classes/{classId}/timetable")
    public List<SlotDto> classTimetable(@PathVariable UUID classId) {
        return slots.findByAssignmentSchoolClassIdOrderByWeekdayAscStartsAtAsc(classId).stream().map(SlotDto::from).toList();
    }

    @GetMapping("/my-timetable")
    public List<SlotDto> myTimetable() {
        return scope.me().map(p -> slots.findByAssignmentTeacherIdOrderByWeekdayAscStartsAtAsc(p.getId()).stream().map(SlotDto::from).toList())
                .orElse(List.of());
    }

    @Operation(summary = "Ajouter un créneau ; refusé si la classe, l'enseignant ou la salle est déjà pris")
    @PostMapping("/timetable")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('timetable.manage')")
    public SlotDto create(@Valid @RequestBody SlotRequest request) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new BadRequestException("L'heure de fin doit suivre l'heure de début.");
        }
        TimetableSlot slot = new TimetableSlot();
        slot.setAssignment(get(assignments, request.assignmentId(), "Cours"));
        slot.setRoom(optional(rooms, request.roomId(), "Salle"));
        slot.setWeekday(request.weekday());
        slot.setStartsAt(request.startsAt());
        slot.setEndsAt(request.endsAt());
        List<String> clashes = clashes(slot);
        if (!clashes.isEmpty()) {
            throw new BadRequestException("Conflit : " + String.join(" ; ", clashes));
        }
        return SlotDto.from(slots.save(slot));
    }

    @DeleteMapping("/timetable/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('timetable.manage')")
    public void delete(@PathVariable UUID id) {
        slots.delete(get(slots, id, "Créneau"));
    }

    List<String> clashes(TimetableSlot slot) {
        List<String> found = new ArrayList<>();
        for (TimetableSlot other : slots.findByWeekday(slot.getWeekday())) {
            boolean overlap = other.getStartsAt().isBefore(slot.getEndsAt()) && slot.getStartsAt().isBefore(other.getEndsAt());
            if (!overlap || Objects.equals(other.getId(), slot.getId())) {
                continue;
            }
            TeachingAssignment a = slot.getAssignment();
            TeachingAssignment b = other.getAssignment();
            String when = other.getStartsAt() + "–" + other.getEndsAt();
            if (a.getSchoolClass().getId().equals(b.getSchoolClass().getId())) {
                found.add("la classe " + b.getSchoolClass().getName() + " a déjà cours " + when);
            }
            if (a.getTeacher() != null && b.getTeacher() != null && a.getTeacher().getId().equals(b.getTeacher().getId())) {
                found.add("l'enseignant est déjà en " + b.getSchoolClass().getName() + " " + when);
            }
            if (slot.getRoom() != null && other.getRoom() != null && slot.getRoom().getId().equals(other.getRoom().getId())) {
                found.add("la salle " + other.getRoom().getName() + " est occupée " + when);
            }
        }
        return found;
    }

    @Operation(summary = "Pointer la présence de l'enseignant à un cours (ou s'auto-pointer)")
    @PostMapping("/lecture-checks")
    public CheckDto check(@Valid @RequestBody CheckRequest request) {
        TimetableSlot slot = get(slots, request.slotId(), "Créneau");
        if (!TeacherScope.can(AcademicsPermissions.TEACHER_PRESENCE)) {
            scope.requireTeaches(slot.getAssignment());
        }
        LocalDate date = request.date() == null ? LocalDate.now() : request.date();
        LectureCheck c = checks.findBySlotIdAndDate(slot.getId(), date).orElseGet(LectureCheck::new);
        c.setSlot(slot);
        c.setTeacher(slot.getAssignment().getTeacher());
        c.setDate(date);
        c.setStatus(request.status());
        c.setArrivedAt(request.arrivedAt());
        c.setRecordedBy(AuthenticatedAccount.require().id());
        c = checks.save(c);
        return new CheckDto(c.getId(), slot.getId(), c.getTeacher() == null ? null : c.getTeacher().getAccount().getName(), date, c.getStatus(), c.getArrivedAt());
    }

    @Operation(summary = "Heures faites par enseignant sur une période (paie des vacataires)")
    @GetMapping("/teaching-hours")
    @PreAuthorize("hasAuthority('teachers.presence')")
    public List<HoursRow> hours(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        var byTeacher = checks.findByDateBetween(from, to).stream().filter(c -> c.getTeacher() != null)
                .collect(java.util.stream.Collectors.groupingBy(c -> c.getTeacher().getId()));
        return byTeacher.values().stream().map(list -> {
            var teacher = list.get(0).getTeacher();
            long absent = list.stream().filter(c -> c.getStatus() == AttendanceStatus.ABSENT).count();
            double minutes = list.stream().filter(c -> c.getStatus() != AttendanceStatus.ABSENT)
                    .mapToLong(c -> java.time.Duration.between(c.getSlot().getStartsAt(), c.getSlot().getEndsAt()).toMinutes()).sum();
            return new HoursRow(teacher.getId(), teacher.getAccount().getName(), list.size(), absent, minutes / 60.0);
        }).sorted(java.util.Comparator.comparing(HoursRow::teacher)).toList();
    }
}

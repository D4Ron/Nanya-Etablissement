package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.CampusRepository;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.Repositories.*;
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

/** Years, periods, cycles, levels, rooms and classes of the current establishment. */
@Tag(name = "Structure de l'établissement")
@RestController
@RequestMapping("/api/school")
@RequiresModule(ModuleKey.SCHOOL)
@RequiredArgsConstructor
@Transactional
public class StructureController {

    private final Years years;
    private final Periods periods;
    private final Cycles cycles;
    private final Levels levels;
    private final Rooms rooms;
    private final Classes classes;
    private final Enrolments enrolments;
    private final CampusRepository campuses;

    public record YearDto(UUID id, String name, LocalDate startsOn, LocalDate endsOn, boolean current) {
        static YearDto from(AcademicYear y) {
            return new YearDto(y.getId(), y.getName(), y.getStartsOn(), y.getEndsOn(), y.isCurrent());
        }
    }

    public record YearRequest(@NotBlank String name, @NotNull LocalDate startsOn, @NotNull LocalDate endsOn, boolean current,
                              PeriodType periodType) {
    }

    public record PeriodDto(UUID id, PeriodType type, int position, String name, LocalDate startsOn, LocalDate endsOn) {
        static PeriodDto from(AcademicPeriod p) {
            return new PeriodDto(p.getId(), p.getType(), p.getPosition(), p.getName(), p.getStartsOn(), p.getEndsOn());
        }
    }

    public record CycleDto(UUID id, CycleType type, String name, PeriodType periodType, int position) {
        static CycleDto from(Cycle c) {
            return new CycleDto(c.getId(), c.getType(), c.getName(), c.getPeriodType(), c.getPosition());
        }
    }

    public record CycleRequest(@NotNull CycleType type, @NotBlank String name, PeriodType periodType, int position) {
    }

    public record LevelDto(UUID id, UUID cycleId, String cycleName, String name, String code, int position, boolean finalLevel) {
        static LevelDto from(Level l) {
            return new LevelDto(l.getId(), l.getCycle().getId(), l.getCycle().getName(), l.getName(), l.getCode(), l.getPosition(), l.isFinalLevel());
        }
    }

    public record LevelRequest(@NotNull UUID cycleId, @NotBlank String name, String code, int position, boolean finalLevel) {
    }

    public record RoomDto(UUID id, UUID campusId, String campusName, String name, RoomType type, Integer capacity, boolean bookable) {
        static RoomDto from(Room r) {
            return new RoomDto(r.getId(), r.getCampus().getId(), r.getCampus().getName(), r.getName(), r.getType(), r.getCapacity(), r.isBookable());
        }
    }

    public record RoomRequest(@NotNull UUID campusId, @NotBlank String name, RoomType type, Integer capacity, Boolean bookable) {
    }

    public record ClassDto(UUID id, UUID yearId, UUID levelId, String levelName, UUID campusId, String campusName, UUID roomId,
                           UUID programmeId, String name, Integer capacity, long pupils) {
    }

    public record ClassRequest(@NotNull UUID yearId, @NotNull UUID levelId, @NotNull UUID campusId, UUID roomId, UUID programmeId,
                               @NotBlank String name, Integer capacity) {
    }

    // ---- years and periods

    @GetMapping("/years")
    @PreAuthorize("hasAuthority('structure.view')")
    public List<YearDto> years() {
        return years.findAllByOrderByStartsOnDesc().stream().map(YearDto::from).toList();
    }

    /** Creates the year and its periods (3 trimesters or 2 semesters, dates split evenly). */
    @PostMapping("/years")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('structure.manage')")
    public YearDto createYear(@Valid @RequestBody YearRequest request) {
        if (!request.endsOn().isAfter(request.startsOn())) {
            throw new BadRequestException("La fin de l'année doit suivre son début.");
        }
        AcademicYear year = new AcademicYear();
        year.setName(request.name());
        year.setStartsOn(request.startsOn());
        year.setEndsOn(request.endsOn());
        year = years.save(year);
        PeriodType type = request.periodType() == null ? PeriodType.TRIMESTER : request.periodType();
        int count = type == PeriodType.TRIMESTER ? 3 : 2;
        long days = request.endsOn().toEpochDay() - request.startsOn().toEpochDay();
        for (int i = 0; i < count; i++) {
            AcademicPeriod p = new AcademicPeriod();
            p.setAcademicYear(year);
            p.setType(type);
            p.setPosition(i + 1);
            p.setName((type == PeriodType.TRIMESTER ? "Trimestre " : "Semestre ") + (i + 1));
            p.setStartsOn(request.startsOn().plusDays(days * i / count));
            p.setEndsOn(i == count - 1 ? request.endsOn() : request.startsOn().plusDays(days * (i + 1) / count - 1));
            periods.save(p);
        }
        if (request.current()) {
            makeCurrent(year.getId());
        }
        return YearDto.from(year);
    }

    @PostMapping("/years/{id}/current")
    @PreAuthorize("hasAuthority('structure.manage')")
    public YearDto makeCurrent(@PathVariable UUID id) {
        AcademicYear target = get(years, id, "Année");
        years.findAll().forEach(y -> y.setCurrent(y.getId().equals(target.getId())));
        return YearDto.from(target);
    }

    @GetMapping("/years/{id}/periods")
    @PreAuthorize("hasAuthority('structure.view')")
    public List<PeriodDto> periods(@PathVariable UUID id) {
        return periods.findByAcademicYearIdOrderByPosition(id).stream().map(PeriodDto::from).toList();
    }

    // ---- cycles and levels

    @GetMapping("/cycles")
    @PreAuthorize("hasAuthority('structure.view')")
    public List<CycleDto> cycles() {
        return cycles.findAllByOrderByPosition().stream().map(CycleDto::from).toList();
    }

    @PostMapping("/cycles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('structure.manage')")
    public CycleDto createCycle(@Valid @RequestBody CycleRequest request) {
        Cycle c = new Cycle();
        c.setType(request.type());
        c.setName(request.name());
        c.setPeriodType(request.periodType() != null ? request.periodType()
                : request.type() == CycleType.UNIVERSITY ? PeriodType.SEMESTER : PeriodType.TRIMESTER);
        c.setPosition(request.position());
        return CycleDto.from(cycles.save(c));
    }

    @GetMapping("/levels")
    @PreAuthorize("hasAuthority('structure.view')")
    public List<LevelDto> levels() {
        return levels.findAllByOrderByCyclePositionAscPositionAsc().stream().map(LevelDto::from).toList();
    }

    @PostMapping("/levels")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('structure.manage')")
    public LevelDto createLevel(@Valid @RequestBody LevelRequest request) {
        Level l = new Level();
        l.setCycle(get(cycles, request.cycleId(), "Cycle"));
        l.setName(request.name());
        l.setCode(request.code());
        l.setPosition(request.position());
        l.setFinalLevel(request.finalLevel());
        return LevelDto.from(levels.save(l));
    }

    // ---- rooms

    @GetMapping("/rooms")
    @PreAuthorize("hasAuthority('structure.view')")
    public List<RoomDto> rooms() {
        return rooms.findAllByOrderByName().stream().map(RoomDto::from).toList();
    }

    @PostMapping("/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('structure.manage')")
    public RoomDto createRoom(@Valid @RequestBody RoomRequest request) {
        Room r = new Room();
        r.setCampus(get(campuses, request.campusId(), "Campus"));
        r.setName(request.name());
        r.setType(request.type() == null ? RoomType.CLASSROOM : request.type());
        r.setCapacity(request.capacity());
        r.setBookable(request.bookable() == null || request.bookable());
        return RoomDto.from(rooms.save(r));
    }

    // ---- classes

    @GetMapping("/classes")
    @PreAuthorize("hasAuthority('structure.view')")
    public List<ClassDto> classes(@RequestParam(required = false) UUID yearId) {
        UUID year = yearId != null ? yearId : years.findFirstByCurrentTrue().map(AcademicYear::getId).orElse(null);
        if (year == null) {
            return List.of();
        }
        return classes.findByAcademicYearIdOrderByName(year).stream().map(this::dto).toList();
    }

    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('structure.manage')")
    public ClassDto createClass(@Valid @RequestBody ClassRequest request) {
        SchoolClass c = new SchoolClass();
        apply(c, request);
        return dto(classes.save(c));
    }

    @PutMapping("/classes/{id}")
    @PreAuthorize("hasAuthority('structure.manage')")
    public ClassDto updateClass(@PathVariable UUID id, @Valid @RequestBody ClassRequest request) {
        SchoolClass c = get(classes, id, "Classe");
        apply(c, request);
        return dto(c);
    }

    private void apply(SchoolClass c, ClassRequest request) {
        c.setAcademicYear(get(years, request.yearId(), "Année"));
        c.setLevel(get(levels, request.levelId(), "Niveau"));
        c.setCampus(get(campuses, request.campusId(), "Campus"));
        c.setRoom(optional(rooms, request.roomId(), "Salle"));
        c.setProgrammeId(request.programmeId());
        c.setName(request.name().trim());
        c.setCapacity(request.capacity());
    }

    private ClassDto dto(SchoolClass c) {
        return new ClassDto(c.getId(), c.getAcademicYear().getId(), c.getLevel().getId(), c.getLevel().getName(), c.getCampus().getId(),
                c.getCampus().getName(), c.getRoom() == null ? null : c.getRoom().getId(), c.getProgrammeId(), c.getName(), c.getCapacity(),
                enrolments.countBySchoolClassIdAndStatus(c.getId(), EnrolmentStatus.ACTIVE));
    }
}

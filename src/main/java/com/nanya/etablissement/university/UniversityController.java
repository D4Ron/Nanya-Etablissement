package com.nanya.etablissement.university;

import com.lowagie.text.Element;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.pdf.Pdf;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.*;
import com.nanya.etablissement.university.UniversityRepos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

@Tag(name = "Université (LMD)")
@RestController
@RequestMapping("/api/university")
@RequiresModule(ModuleKey.UNIVERSITY)
@RequiredArgsConstructor
@Transactional
public class UniversityController {

    private final Faculties faculties;
    private final Departments departments;
    private final Programmes programmes;
    private final Units units;
    private final Results results;
    private final Levels levels;
    private final Classes classes;
    private final Periods periods;
    private final Students students;
    private final Enrolments enrolments;
    private final SchoolService school;
    private final Lmd lmd;
    private final ObjectMapper json;

    public record FacultyRequest(@NotBlank String name, String code, FacultyKind kind, boolean affiliated) {
    }

    public record FacultyDto(UUID id, String name, String code, FacultyKind kind, boolean affiliated) {
        static FacultyDto from(Faculty f) {
            return new FacultyDto(f.getId(), f.getName(), f.getCode(), f.getKind(), f.isAffiliated());
        }
    }

    public record DepartmentRequest(@NotNull UUID facultyId, @NotBlank String name) {
    }

    public record ProgrammeRequest(@NotNull UUID departmentId, @NotBlank String name, String code, Track track, Integer durationYears,
                                   String admissionRequirement) {
    }

    public record ProgrammeDto(UUID id, String name, String code, Track track, int durationYears, String department, String faculty,
                               FacultyKind kind, String admissionRequirement) {
        static ProgrammeDto from(Programme p) {
            return new ProgrammeDto(p.getId(), p.getName(), p.getCode(), p.getTrack(), p.getDurationYears(), p.getDepartment().getName(),
                    p.getDepartment().getFaculty().getName(), p.getDepartment().getFaculty().getKind(), p.getAdmissionRequirement());
        }
    }

    public record UnitRequest(@NotNull UUID levelId, int semester, @NotBlank String code, @NotBlank String name, int credits,
                              BigDecimal eliminatoryMark) {
    }

    public record UnitDto(UUID id, int semester, String code, String name, int credits, BigDecimal eliminatoryMark) {
        static UnitDto from(TeachingUnit u) {
            return new UnitDto(u.getId(), u.getSemester(), u.getCode(), u.getName(), u.getCredits(), u.getEliminatoryMark());
        }
    }

    @GetMapping("/faculties")
    public List<FacultyDto> faculties() {
        return faculties.findAllByOrderByName().stream().map(FacultyDto::from).toList();
    }

    @PostMapping("/faculties")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('university.manage')")
    public FacultyDto createFaculty(@Valid @RequestBody FacultyRequest r) {
        Faculty f = new Faculty();
        f.setName(r.name());
        f.setCode(r.code());
        f.setKind(r.kind() == null ? FacultyKind.FACULTY : r.kind());
        f.setAffiliated(r.affiliated());
        return FacultyDto.from(faculties.save(f));
    }

    public record DepartmentDto(UUID id, String name) {
    }

    @GetMapping("/faculties/{facultyId}/departments")
    public List<DepartmentDto> departments(@PathVariable UUID facultyId) {
        return departments.findByFacultyIdOrderByName(facultyId).stream().map(d -> new DepartmentDto(d.getId(), d.getName())).toList();
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('university.manage')")
    public UUID createDepartment(@Valid @RequestBody DepartmentRequest r) {
        Department d = new Department();
        d.setFaculty(get(faculties, r.facultyId(), "Faculté"));
        d.setName(r.name());
        return departments.save(d).getId();
    }

    @GetMapping("/programmes")
    public List<ProgrammeDto> programmes() {
        return programmes.findAllByOrderByName().stream().map(ProgrammeDto::from).toList();
    }

    @PostMapping("/programmes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('university.manage')")
    public ProgrammeDto createProgramme(@Valid @RequestBody ProgrammeRequest r) {
        Programme p = new Programme();
        p.setDepartment(get(departments, r.departmentId(), "Département"));
        p.setName(r.name());
        p.setCode(r.code());
        p.setTrack(r.track() == null ? Track.LICENCE : r.track());
        p.setDurationYears(r.durationYears() == null ? (p.getTrack() == Track.MASTER ? 2 : 3) : r.durationYears());
        p.setAdmissionRequirement(r.admissionRequirement());
        return ProgrammeDto.from(programmes.save(p));
    }

    @GetMapping("/levels/{levelId}/units")
    public List<UnitDto> units(@PathVariable UUID levelId, @RequestParam(defaultValue = "1") int semester) {
        return units.findByLevelIdAndSemesterOrderByCode(levelId, semester).stream().map(UnitDto::from).toList();
    }

    @PostMapping("/units")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('university.manage')")
    public UnitDto createUnit(@Valid @RequestBody UnitRequest r) {
        TeachingUnit u = new TeachingUnit();
        u.setLevel(get(levels, r.levelId(), "Niveau"));
        u.setSemester(r.semester() <= 0 ? 1 : r.semester());
        u.setCode(r.code());
        u.setName(r.name());
        u.setCredits(r.credits());
        if (r.eliminatoryMark() != null) {
            u.setEliminatoryMark(r.eliminatoryMark());
        }
        return UnitDto.from(units.save(u));
    }

    @Operation(summary = "Jury : moyennes par UE, compensation, crédits acquis")
    @GetMapping("/classes/{classId}/jury")
    @PreAuthorize("hasAuthority('university.jury')")
    public List<Lmd.StudentSemester> jury(@PathVariable UUID classId, @RequestParam UUID periodId) {
        return lmd.semester(get(classes, classId, "Classe"), get(periods, periodId, "Semestre"));
    }

    @Operation(summary = "Clore le semestre : les résultats sont enregistrés et conservés")
    @PostMapping("/classes/{classId}/jury/close")
    @PreAuthorize("hasAuthority('university.jury')")
    public List<Lmd.StudentSemester> close(@PathVariable UUID classId, @RequestParam UUID periodId) {
        SchoolClass schoolClass = get(classes, classId, "Classe");
        AcademicPeriod period = get(periods, periodId, "Semestre");
        List<Lmd.StudentSemester> rows = lmd.semester(schoolClass, period);
        for (Lmd.StudentSemester row : rows) {
            Enrolment enrolment = enrolments.findByStudentIdAndAcademicYearId(row.studentId(), period.getAcademicYear().getId()).orElseThrow();
            SemesterResult r = results.findByEnrolmentIdAndPeriodId(enrolment.getId(), periodId).orElseGet(SemesterResult::new);
            r.setEnrolment(enrolment);
            r.setPeriod(period);
            r.setAverage(row.average());
            r.setCreditsEarned(row.creditsEarned());
            r.setCreditsTotal(row.creditsTotal());
            r.setValidated(row.validated());
            r.setUnits(json.writeValueAsString(row.units()));
            r.setClosedBy(AuthenticatedAccount.require().id());
            results.save(r);
        }
        return rows;
    }

    @Operation(summary = "Relevé de notes PDF (tous les semestres clos)")
    @GetMapping(value = "/students/{studentId}/transcript", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAuthority('university.jury') or hasAuthority('reports.print')")
    public ResponseEntity<byte[]> transcript(@PathVariable UUID studentId) {
        Student s = get(students, studentId, "Étudiant");
        List<SemesterResult> list = results.findByEnrolmentStudentIdOrderByPeriodStartsOn(studentId);
        var e = school.establishment();
        byte[] bytes = Pdf.a4(pdf -> {
            pdf.text(e.getName(), 12, true, Element.ALIGN_CENTER);
            pdf.title("Relevé de notes");
            pdf.text(s.fullName() + "   ·   Matricule " + s.getMatricule(), 10, false, Element.ALIGN_LEFT);
            pdf.space();
            List<List<String>> rows = new ArrayList<>();
            rows.add(List.of("Année", "Niveau", "Semestre", "Moyenne", "Crédits", "Résultat"));
            int total = 0;
            for (SemesterResult r : list) {
                total += r.getCreditsEarned();
                rows.add(List.of(r.getPeriod().getAcademicYear().getName(), r.getEnrolment().getSchoolClass().getLevel().getName(),
                        r.getPeriod().getName(), Pdf.num(r.getAverage()), r.getCreditsEarned() + " / " + r.getCreditsTotal(),
                        r.isValidated() ? "Validé" : "Non validé"));
            }
            pdf.table(new float[]{1.4f, 1, 1.3f, 1, 1.1f, 1.2f}, rows);
            pdf.space();
            pdf.text("Crédits capitalisés : " + total, 10.5f, true, Element.ALIGN_LEFT);
            pdf.space();
            pdf.text("Le Chef du service académique", 9.5f, false, Element.ALIGN_RIGHT);
        });
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"releve.pdf\"")
                .contentType(MediaType.APPLICATION_PDF).body(bytes);
    }
}

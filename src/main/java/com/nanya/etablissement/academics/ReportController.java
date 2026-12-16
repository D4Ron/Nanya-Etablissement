package com.nanya.etablissement.academics;

import com.lowagie.text.Element;
import com.nanya.etablissement.academics.Repos.*;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.pdf.Pdf;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/** Class results, report cards (PDF), deliberation and end-of-year decisions, report-card settings. */
@Tag(name = "Résultats, bulletins, délibérations")
@RestController
@RequestMapping("/api/academics")
@RequiresModule(ModuleKey.ACADEMICS)
@RequiredArgsConstructor
@Transactional
public class ReportController {

    private final GradeBook book;
    private final Classes classes;
    private final Periods periods;
    private final Students students;
    private final Enrolments enrolments;
    private final Decisions decisions;
    private final Settings settings;
    private final Attendance attendance;
    private final SchoolService school;

    public record DecisionRow(UUID enrolmentId, UUID studentId, String student, BigDecimal annualAverage, Integer rank,
                              DecisionType suggested, DecisionType decision) {
    }

    public record DecisionInput(@NotNull UUID enrolmentId, @NotNull DecisionType decision, String notes) {
    }

    public record SettingsDto(String style, boolean showRank, String ministryLine, String motto, BigDecimal passMark) {
    }

    @GetMapping("/classes/{classId}/results")
    @PreAuthorize("hasAuthority('grades.view')")
    public GradeBook.ClassReport results(@PathVariable UUID classId, @RequestParam UUID periodId) {
        return book.classReport(get(classes, classId, "Classe"), get(periods, periodId, "Période"), false);
    }

    @GetMapping("/classes/{classId}/year-results")
    @PreAuthorize("hasAuthority('grades.view')")
    public List<GradeBook.YearRow> yearResults(@PathVariable UUID classId) {
        return book.yearReport(get(classes, classId, "Classe"));
    }

    @Operation(summary = "Délibération : moyenne annuelle, rang, décision proposée et décision retenue")
    @GetMapping("/classes/{classId}/deliberation")
    @PreAuthorize("hasAuthority('results.deliberate')")
    public List<DecisionRow> deliberation(@PathVariable UUID classId) {
        SchoolClass schoolClass = get(classes, classId, "Classe");
        List<GradeBook.YearRow> rows = book.yearReport(schoolClass);
        Map<UUID, YearDecision> taken = new HashMap<>();
        decisions.findByEnrolmentIdIn(rows.stream().map(GradeBook.YearRow::enrolmentId).toList())
                .forEach(d -> taken.put(d.getEnrolment().getId(), d));
        return rows.stream().map(r -> new DecisionRow(r.enrolmentId(), r.studentId(), r.name(), r.average(), r.rank(),
                book.suggest(r.average(), schoolClass.getLevel()),
                Optional.ofNullable(taken.get(r.enrolmentId())).map(YearDecision::getDecision).orElse(null))).toList();
    }

    @PutMapping("/classes/{classId}/deliberation")
    @PreAuthorize("hasAuthority('results.deliberate')")
    public List<DecisionRow> decide(@PathVariable UUID classId, @Valid @RequestBody List<DecisionInput> input) {
        Map<UUID, GradeBook.YearRow> rows = new HashMap<>();
        book.yearReport(get(classes, classId, "Classe")).forEach(r -> rows.put(r.enrolmentId(), r));
        for (DecisionInput in : input) {
            GradeBook.YearRow row = rows.get(in.enrolmentId());
            if (row == null) {
                throw new BadRequestException("Inscription hors de cette classe.");
            }
            YearDecision d = decisions.findByEnrolmentId(in.enrolmentId()).orElseGet(YearDecision::new);
            d.setEnrolment(get(enrolments, in.enrolmentId(), "Inscription"));
            d.setAnnualAverage(row.average());
            d.setRank(row.rank());
            d.setDecision(in.decision());
            d.setNotes(in.notes());
            d.setDecidedBy(AuthenticatedAccount.require().id());
            decisions.save(d);
            if (in.decision() == DecisionType.GRADUATED) {
                d.getEnrolment().setStatus(EnrolmentStatus.COMPLETED);
                d.getEnrolment().getStudent().setStatus(StudentStatus.GRADUATED);
            }
        }
        return deliberation(classId);
    }

    @GetMapping("/report-settings")
    public SettingsDto settings() {
        ReportSettings s = book.settings();
        return new SettingsDto(s.getStyle(), s.isShowRank(), s.getMinistryLine(), s.getMotto(), s.getPassMark());
    }

    @PutMapping("/report-settings")
    @PreAuthorize("hasAuthority('curriculum.manage')")
    public SettingsDto updateSettings(@RequestBody SettingsDto request) {
        ReportSettings s = settings.findFirstBy().orElseGet(() -> settings.save(new ReportSettings()));
        s.setStyle("SIMPLE".equals(request.style()) ? "SIMPLE" : "COEFFICIENTS");
        s.setShowRank(request.showRank());
        s.setMinistryLine(request.ministryLine());
        s.setMotto(request.motto());
        if (request.passMark() != null) {
            s.setPassMark(request.passMark());
        }
        return settings();
    }

    @Operation(summary = "Bulletin PDF d'un élève pour une période")
    @GetMapping(value = "/students/{studentId}/report-card", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAuthority('reports.print')")
    public ResponseEntity<byte[]> reportCard(@PathVariable UUID studentId, @RequestParam UUID periodId) {
        return pdf("bulletin.pdf", reportCardPdf(get(students, studentId, "Élève"), get(periods, periodId, "Période"), false));
    }

    /** Also used by the parent space (published marks only). */
    public byte[] reportCardPdf(Student student, AcademicPeriod period, boolean publishedOnly) {
        Enrolment enrolment = enrolments.findByStudentIdAndAcademicYearId(student.getId(), period.getAcademicYear().getId())
                .orElseThrow(() -> new BadRequestException("L'élève n'est pas inscrit cette année-là."));
        SchoolClass schoolClass = enrolment.getSchoolClass();
        GradeBook.ClassReport report = book.classReport(schoolClass, period, publishedOnly);
        GradeBook.Row row = report.students().stream().filter(r -> r.studentId().equals(student.getId())).findFirst().orElseThrow();
        ReportSettings s = book.settings();
        Establishment e = school.establishment();
        long absences = attendance.findByStudentIdAndDateBetweenOrderByDateDesc(student.getId(), period.getStartsOn(), period.getEndsOn())
                .stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
        boolean coefficients = !"SIMPLE".equals(s.getStyle());
        return Pdf.a4(pdf -> {
            if (s.getMinistryLine() != null) {
                pdf.text(s.getMinistryLine(), 8.5f, false, Element.ALIGN_CENTER);
            }
            pdf.text(e.getName(), 12, true, Element.ALIGN_CENTER);
            pdf.muted(Objects.toString(e.getAddress(), "") + "  " + Objects.toString(e.getPhone(), ""));
            pdf.title("Bulletin de notes — " + period.getName() + " " + period.getAcademicYear().getName());
            pdf.text(student.fullName() + "   ·   Matricule " + student.getMatricule() + "   ·   Classe " + schoolClass.getName()
                    + "   ·   Effectif " + report.students().size(), 9.5f, false, Element.ALIGN_LEFT);
            pdf.space();
            List<List<String>> rows = new ArrayList<>();
            rows.add(coefficients ? List.of("Matière", "Moyenne /20", "Coef.", "Points", "Moy. classe", "Min", "Max", "Enseignant")
                    : List.of("Matière", "Moyenne /20", "Moy. classe", "Min", "Max", "Enseignant"));
            for (GradeBook.SubjectColumn c : report.subjects()) {
                BigDecimal avg = row.subjects().get(c.assignmentId());
                List<String> line = new ArrayList<>(List.of(c.subject(), Pdf.num(avg)));
                if (coefficients) {
                    line.add(c.coefficient().stripTrailingZeros().toPlainString());
                    line.add(avg == null ? "—" : Pdf.num(avg.multiply(c.coefficient())));
                }
                line.addAll(List.of(Pdf.num(c.mean()), Pdf.num(c.min()), Pdf.num(c.max()), Objects.toString(c.teacher(), "")));
                rows.add(line);
            }
            pdf.table(coefficients ? new float[]{3, 1.4f, 1, 1.2f, 1.4f, 1, 1, 2.4f} : new float[]{3, 1.4f, 1.4f, 1, 1, 2.6f}, rows);
            pdf.space();
            pdf.text("Moyenne générale : " + Pdf.num(row.average()) + " / 20"
                    + (s.isShowRank() ? "     Rang : " + GradeBook.ordinal(row.rank()) + " sur " + report.students().size() : "")
                    + "     Moyenne de la classe : " + Pdf.num(report.classMean()), 10.5f, true, Element.ALIGN_LEFT);
            pdf.text("Absences sur la période : " + absences, 9.5f, false, Element.ALIGN_LEFT);
            pdf.text(row.average() == null ? "" : row.average().compareTo(s.getPassMark()) >= 0 ? "Travail satisfaisant." : "Doit fournir plus d'efforts.",
                    9.5f, false, Element.ALIGN_LEFT);
            pdf.space();
            pdf.text("Le Directeur / La Directrice des études", 9.5f, false, Element.ALIGN_RIGHT);
            if (s.getMotto() != null) {
                pdf.muted(s.getMotto());
            }
        });
    }

    static ResponseEntity<byte[]> pdf(String name, byte[] bytes) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + name + "\"")
                .contentType(MediaType.APPLICATION_PDF).body(bytes);
    }
}

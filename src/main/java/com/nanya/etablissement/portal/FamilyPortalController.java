package com.nanya.etablissement.portal;

import com.nanya.etablissement.academics.*;
import com.nanya.etablissement.academics.Repos.Attendance;
import com.nanya.etablissement.academics.Repos.Grades;
import com.nanya.etablissement.academics.Repos.Lessons;
import com.nanya.etablissement.academics.Repos.Slots;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.payments.OnlinePayment;
import com.nanya.etablissement.core.payments.OnlinePayments;
import com.nanya.etablissement.core.payments.PaymentProvider;
import com.nanya.etablissement.core.tenancy.CurrentTenant;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.finance.FinanceController;
import com.nanya.etablissement.finance.FinanceRepos.Invoices;
import com.nanya.etablissement.finance.Invoice;
import com.nanya.etablissement.finance.InvoicePaymentHandler;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/**
 * Parent and student space. A parent sees the children linked to their phone number, a
 * student sees themself; marks only once published.
 */
@Tag(name = "Espace parent et élève")
@RestController
@RequestMapping("/api/portal")
@RequiresModule(ModuleKey.SCHOOL)
@PreAuthorize("hasAuthority('portal.family')")
@RequiredArgsConstructor
@Transactional
public class FamilyPortalController {

    private final SchoolService school;
    private final Students students;
    private final Enrolments enrolments;
    private final Periods periods;
    private final Grades grades;
    private final Attendance attendance;
    private final Slots slots;
    private final Lessons lessons;
    private final Invoices invoices;
    private final ReportController reports;
    private final OnlinePayments online;
    private final com.nanya.etablissement.finance.FeeStanding standing;
    private final com.nanya.etablissement.core.org.EstablishmentRepository establishments;

    public record Child(UUID id, String name, String matricule, String className, UUID classId, UUID yearId) {
    }

    public record GradeLine(String subject, String assessment, LocalDate heldOn, BigDecimal score, BigDecimal maxScore, boolean absent,
                            String period, Instant publishedAt) {
    }

    public record AttendanceLine(LocalDate date, String status, Integer minutesLate, boolean justified, String reason) {
    }

    public record SlotLine(int weekday, String startsAt, String endsAt, String subject, String teacher, String room) {
    }

    public record HomeworkLine(String subject, String title, String homework, LocalDate dueOn) {
    }

    public record InvoiceLine(UUID id, String number, BigDecimal total, BigDecimal paid, BigDecimal balance, BigDecimal overdue,
                              boolean onlinePayment) {
    }

    public record PayRequest(BigDecimal amount, String phone, String returnUrl) {
    }

    @GetMapping("/children")
    public List<Child> children() {
        return mine().stream().map(this::child).toList();
    }

    public record PeriodLine(UUID id, String name) {
    }

    @Operation(summary = "Périodes de l'année de l'enfant (pour choisir le bulletin)")
    @GetMapping("/children/{id}/periods")
    @RequiresModule(ModuleKey.ACADEMICS)
    public List<PeriodLine> periods(@PathVariable UUID id) {
        Child c = child(check(id));
        if (c.yearId() == null) {
            return List.of();
        }
        return periods.findByAcademicYearIdOrderByPosition(c.yearId()).stream().map(p -> new PeriodLine(p.getId(), p.getName())).toList();
    }

    @GetMapping("/children/{id}/grades")
    @RequiresModule(ModuleKey.ACADEMICS)
    public List<GradeLine> grades(@PathVariable UUID id) {
        return grades.publishedFor(check(id).getId()).stream().map(g -> new GradeLine(g.getAssessment().getAssignment().getSubject().getName(),
                g.getAssessment().getTitle(), g.getAssessment().getHeldOn(), g.getScore(), g.getAssessment().getMaxScore(), g.isAbsent(),
                g.getAssessment().getPeriod().getName(), g.getAssessment().getPublishedAt())).toList();
    }

    @GetMapping("/children/{id}/attendance")
    @RequiresModule(ModuleKey.ACADEMICS)
    public List<AttendanceLine> attendance(@PathVariable UUID id) {
        return attendance.findByStudentIdAndDateBetweenOrderByDateDesc(check(id).getId(), LocalDate.now().minusDays(120), LocalDate.now())
                .stream().filter(a -> a.getStatus() != com.nanya.etablissement.academics.AttendanceStatus.PRESENT)
                .map(a -> new AttendanceLine(a.getDate(), a.getStatus().name(), a.getMinutesLate(), a.isJustified(), a.getReason())).toList();
    }

    @GetMapping("/children/{id}/timetable")
    @RequiresModule(ModuleKey.ACADEMICS)
    public List<SlotLine> timetable(@PathVariable UUID id) {
        Child c = child(check(id));
        if (c.classId() == null) {
            return List.of();
        }
        return slots.findByAssignmentSchoolClassIdOrderByWeekdayAscStartsAtAsc(c.classId()).stream().map(s -> new SlotLine(s.getWeekday(),
                s.getStartsAt().toString(), s.getEndsAt().toString(), s.getAssignment().getSubject().getName(),
                s.getAssignment().getTeacher() == null ? null : s.getAssignment().getTeacher().getAccount().getName(),
                s.getRoom() == null ? null : s.getRoom().getName())).toList();
    }

    @GetMapping("/children/{id}/homework")
    @RequiresModule(ModuleKey.ACADEMICS)
    public List<HomeworkLine> homework(@PathVariable UUID id) {
        Child c = child(check(id));
        if (c.classId() == null) {
            return List.of();
        }
        return lessons.findByAssignmentSchoolClassIdAndHomeworkDueOnGreaterThanEqualOrderByHomeworkDueOn(c.classId(), LocalDate.now()).stream()
                .map(l -> new HomeworkLine(l.getAssignment().getSubject().getName(), l.getTitle(), l.getHomework(), l.getHomeworkDueOn())).toList();
    }

    @GetMapping(value = "/children/{id}/report-card", produces = MediaType.APPLICATION_PDF_VALUE)
    @RequiresModule(ModuleKey.ACADEMICS)
    public ResponseEntity<byte[]> reportCard(@PathVariable UUID id, @RequestParam UUID periodId) {
        byte[] pdf = reports.reportCardPdf(check(id), get(periods, periodId, "Période"), true);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"bulletin.pdf\"")
                .contentType(MediaType.APPLICATION_PDF).body(pdf);
    }

    @GetMapping("/children/{id}/invoices")
    @RequiresModule(ModuleKey.FINANCE)
    public List<InvoiceLine> invoices(@PathVariable UUID id) {
        String currency = school.establishment().getCountry().getCurrencyCode();
        boolean available = online.available(currency);
        return invoices.findByStudentIdOrderByIssuedOnDesc(check(id).getId()).stream().map(i -> new InvoiceLine(i.getId(), i.getNumber(),
                i.getTotal(), i.getPaid(), i.balance(), i.overdue(LocalDate.now()), available && i.balance().signum() > 0)).toList();
    }

    /** Same colour as the office sees; the family sees its own amounts and dates. */
    public record StandingLine(String level, String message, java.math.BigDecimal overdue, java.math.BigDecimal dueSoon,
                               LocalDate nextDue, java.math.BigDecimal nextAmount, LocalDate waiverUntil, boolean accessAllowed) {
    }

    @Operation(summary = "Situation des frais de l'enfant : à jour (vert), échéance proche (jaune), en retard (rouge)")
    @GetMapping("/children/{id}/standing")
    @RequiresModule(ModuleKey.FINANCE)
    public StandingLine standing(@PathVariable UUID id) {
        var s = standing.of(check(id), LocalDate.now());
        return new StandingLine(s.level().name(), s.message(), s.overdue(), s.dueSoon(), s.nextDue(), s.nextAmount(), s.waiverUntil(),
                s.accessAllowed());
    }

    @Operation(summary = "Payer en ligne (Mobile Money) : renvoie l'adresse de la page de paiement")
    @PostMapping("/invoices/{invoiceId}/pay")
    @RequiresModule(ModuleKey.FINANCE)
    public Map<String, Object> pay(@PathVariable UUID invoiceId, @RequestBody PayRequest request) {
        Invoice invoice = get(invoices, invoiceId, "Facture");
        check(invoice.getStudent().getId());
        var e = school.establishment();
        BigDecimal amount = request.amount() == null ? invoice.balance() : request.amount().min(invoice.balance());
        var account = AuthenticatedAccount.require();
        PaymentProvider.Started started = online.start(new OnlinePayments.Request(e.getId(), InvoicePaymentHandler.PURPOSE, invoice.getId(),
                account.id(), amount, e.getCountry().getCurrencyCode(), request.phone(),
                "Scolarité " + invoice.getStudent().fullName() + " — facture " + invoice.getNumber(), account.name(), null,
                e.getCountry().getCode(), request.returnUrl() == null ? "https://nanya.app/paiement" : request.returnUrl()));
        return Map.of("redirectUrl", started.redirectUrl(), "reference", started.reference());
    }

    @Operation(summary = "Où en est mon paiement en ligne (le reçu est créé dès qu'il est confirmé)")
    @GetMapping("/online-payments/{id}")
    public Map<String, Object> paymentStatus(@PathVariable UUID id) {
        OnlinePayment p = online.find(id).filter(x -> x.getAccountId() != null && x.getAccountId().equals(AuthenticatedAccount.require().id()))
                .orElseThrow(() -> new ForbiddenException("Paiement introuvable"));
        p = online.refresh(p.getId());
        return Map.of("status", p.getStatus(), "applied", p.isApplied());
    }

    private List<Student> mine() {
        UUID account = AuthenticatedAccount.require().id();
        CurrentTenant tenant = TenantContext.require();
        List<Student> list = new ArrayList<>();
        if (tenant.roles().contains(com.nanya.etablissement.core.identity.Role.PARENT)) {
            list.addAll(school.childrenOf(account));
        }
        students.findByAccountId(account).ifPresent(list::add);
        return list.stream().distinct().toList();
    }

    private Student check(UUID studentId) {
        return mine().stream().filter(s -> s.getId().equals(studentId)).findFirst()
                .orElseThrow(() -> new ForbiddenException("Cet élève n'est pas rattaché à votre compte."));
    }

    private Child child(Student s) {
        Optional<Enrolment> current = enrolments.findByStudentIdOrderByEnrolledOnDesc(s.getId()).stream()
                .filter(e -> e.getStatus() == EnrolmentStatus.ACTIVE).findFirst();
        return new Child(s.getId(), s.fullName(), s.getMatricule(), current.map(e -> e.getSchoolClass().getName()).orElse(null),
                current.map(e -> e.getSchoolClass().getId()).orElse(null), current.map(e -> e.getAcademicYear().getId()).orElse(null));
    }
}

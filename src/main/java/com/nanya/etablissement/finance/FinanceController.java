package com.nanya.etablissement.finance;

import com.lowagie.text.Element;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.pdf.Pdf;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.finance.FinanceRepos.*;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.*;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.nanya.etablissement.core.common.Lookup.get;
import static com.nanya.etablissement.core.common.Lookup.optional;

@Tag(name = "Finances")
@RestController
@RequestMapping("/api/finance")
@RequiresModule(ModuleKey.FINANCE)
@RequiredArgsConstructor
@Transactional
public class FinanceController {

    private final Fees fees;
    private final Invoices invoices;
    private final Payments payments;
    private final Slips slips;
    private final StatementLines lines;
    private final Years years;
    private final Levels levels;
    private final Classes classes;
    private final Enrolments enrolments;
    private final Students students;
    private final StudentGuardians studentGuardians;
    private final BillingService billing;
    private final BankReconciliation bank;
    private final SchoolService school;

    public record FeeRequest(@NotNull UUID yearId, UUID levelId, UUID programmeId, @NotBlank String name, @NotNull BigDecimal amount,
                             LocalDate dueOn, Boolean mandatory, String decisionRef) {
    }

    public record FeeDto(UUID id, String name, BigDecimal amount, LocalDate dueOn, String level, UUID programmeId, boolean mandatory,
                         String decisionRef) {
        static FeeDto from(FeeItem f) {
            return new FeeDto(f.getId(), f.getName(), f.getAmount(), f.getDueOn(), f.getLevel() == null ? null : f.getLevel().getName(),
                    f.getProgrammeId(), f.isMandatory(), f.getDecisionRef());
        }
    }

    public record LineDto(String label, BigDecimal amount, LocalDate dueOn) {
    }

    public record InvoiceDto(UUID id, String number, UUID studentId, String student, String className, LocalDate issuedOn, BigDecimal total,
                             BigDecimal paid, BigDecimal balance, BigDecimal overdue, List<LineDto> lines) {
        static InvoiceDto from(Invoice i) {
            return new InvoiceDto(i.getId(), i.getNumber(), i.getStudent().getId(), i.getStudent().fullName(),
                    i.getEnrolment().getSchoolClass().getName(), i.getIssuedOn(), i.getTotal(), i.getPaid(), i.balance(),
                    i.overdue(LocalDate.now()), i.getLines().stream().map(l -> new LineDto(l.getLabel(), l.getAmount(), l.getDueOn())).toList());
        }
    }

    public record PaymentRequest(@NotNull UUID invoiceId, @NotNull BigDecimal amount, @NotNull PaymentMethod method, String reference,
                                 String payerName, LocalDate paidOn) {
    }

    public record PaymentDto(UUID id, String receiptNumber, UUID invoiceId, String student, BigDecimal amount, LocalDate paidOn,
                             PaymentMethod method, String reference, String payerName) {
        static PaymentDto from(Payment p) {
            return new PaymentDto(p.getId(), p.getReceiptNumber(), p.getInvoice().getId(), p.getInvoice().getStudent().fullName(),
                    p.getAmount(), p.getPaidOn(), p.getMethod(), p.getReference(), p.getPayerName());
        }
    }

    public record SlipRequest(@NotNull UUID invoiceId, @NotBlank String bank, @NotBlank String reference, @NotNull BigDecimal amount,
                              @NotNull LocalDate paidOn, String payerName) {
    }

    public record SlipDto(UUID id, String invoice, String student, String bank, String reference, BigDecimal amount, LocalDate paidOn,
                          SlipStatus status, String issue) {
        static SlipDto from(BankSlip s) {
            return new SlipDto(s.getId(), s.getInvoice().getNumber(), s.getInvoice().getStudent().fullName(), s.getBank(), s.getReference(),
                    s.getAmount(), s.getPaidOn(), s.getStatus(), s.getIssue());
        }
    }

    public record StatementLineDto(UUID id, String bank, LocalDate bookedOn, String reference, BigDecimal amount, String description) {
    }

    public record ArrearsRow(UUID invoiceId, UUID studentId, String student, String className, BigDecimal total, BigDecimal paid,
                             BigDecimal overdue, String familyPhone) {
    }

    public record DailyReport(LocalDate day, String currency, BigDecimal total, Map<PaymentMethod, BigDecimal> byMethod, int receipts,
                              List<PaymentDto> payments, int slipsPending, BigDecimal billedThisYear, BigDecimal collectedThisYear,
                              BigDecimal outstandingThisYear) {
    }

    // ---- fees

    @GetMapping("/fees")
    @PreAuthorize("hasAuthority('billing.view')")
    public List<FeeDto> fees(@RequestParam UUID yearId) {
        return fees.findByAcademicYearIdOrderByDueOnAsc(yearId).stream().map(FeeDto::from).toList();
    }

    @Operation(summary = "Ajouter un frais (ou une tranche). Ajouté en cours d'année, il va sur les factures déjà émises.")
    @PostMapping("/fees")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('fees.manage')")
    public Map<String, Object> createFee(@Valid @RequestBody FeeRequest r) {
        if (r.amount().signum() <= 0) {
            throw new BadRequestException("Montant invalide.");
        }
        FeeItem f = new FeeItem();
        f.setAcademicYear(get(years, r.yearId(), "Année"));
        f.setLevel(optional(levels, r.levelId(), "Niveau"));
        f.setProgrammeId(r.programmeId());
        f.setName(r.name());
        f.setAmount(r.amount());
        f.setDueOn(r.dueOn());
        f.setMandatory(r.mandatory() == null || r.mandatory());
        f.setDecisionRef(r.decisionRef());
        f = fees.save(f);
        int updated = f.isMandatory() ? billing.spread(f) : 0;
        return Map.of("fee", FeeDto.from(f), "invoicesUpdated", updated);
    }

    // ---- invoices

    @Operation(summary = "Facturer tous les élèves inscrits d'une classe (sans doublon)")
    @PostMapping("/classes/{classId}/invoices")
    @PreAuthorize("hasAuthority('fees.manage')")
    public List<InvoiceDto> invoiceClass(@PathVariable UUID classId) {
        get(classes, classId, "Classe");
        return enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(classId, EnrolmentStatus.ACTIVE).stream()
                .map(billing::invoiceFor).map(InvoiceDto::from).toList();
    }

    @GetMapping("/students/{studentId}/invoices")
    @PreAuthorize("hasAuthority('billing.view')")
    public List<InvoiceDto> studentInvoices(@PathVariable UUID studentId) {
        get(students, studentId, "Élève");
        return invoices.findByStudentIdOrderByIssuedOnDesc(studentId).stream().map(InvoiceDto::from).toList();
    }

    @GetMapping("/invoices/{id}/payments")
    @PreAuthorize("hasAuthority('billing.view')")
    public List<PaymentDto> invoicePayments(@PathVariable UUID id) {
        return payments.findByInvoiceIdOrderByPaidOn(id).stream().map(PaymentDto::from).toList();
    }

    // ---- payments at the desk

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('payments.record')")
    public PaymentDto pay(@Valid @RequestBody PaymentRequest r) {
        if (r.method() == PaymentMethod.BANK_DEPOSIT) {
            throw new BadRequestException("Un versement bancaire s'enregistre par son bordereau (/api/finance/slips), confirmé par le relevé.");
        }
        return PaymentDto.from(billing.record(get(invoices, r.invoiceId(), "Facture"), r.amount(), r.method(), r.reference(), r.payerName(), r.paidOn()));
    }

    @GetMapping(value = "/payments/{id}/receipt", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAuthority('billing.view')")
    public ResponseEntity<byte[]> receipt(@PathVariable UUID id) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"recu.pdf\"")
                .contentType(MediaType.APPLICATION_PDF).body(receiptPdf(get(payments, id, "Paiement")));
    }

    public byte[] receiptPdf(Payment p) {
        var e = school.establishment();
        Invoice i = p.getInvoice();
        return Pdf.a4(pdf -> {
            pdf.text(e.getName(), 12, true, Element.ALIGN_CENTER);
            pdf.muted(Objects.toString(e.getAddress(), "") + "  " + Objects.toString(e.getPhone(), ""));
            pdf.title("Reçu n° " + p.getReceiptNumber());
            pdf.table(new float[]{1.3f, 2.7f}, List.of(
                    List.of("Élément", "Détail"),
                    List.of("Élève", i.getStudent().fullName() + " (" + i.getStudent().getMatricule() + ")"),
                    List.of("Facture", i.getNumber()),
                    List.of("Montant reçu", billing.format(p.getAmount())),
                    List.of("Date", p.getPaidOn().toString()),
                    List.of("Mode", p.getMethod().name().replace('_', ' ').toLowerCase()),
                    List.of("Référence", Objects.toString(p.getReference(), "—")),
                    List.of("Payé par", Objects.toString(p.getPayerName(), "—")),
                    List.of("Reste à payer", billing.format(i.balance()))));
            pdf.space();
            pdf.text("Le service comptable", 9.5f, false, Element.ALIGN_RIGHT);
        });
    }

    // ---- bank

    @Operation(summary = "Enregistrer un bordereau de versement apporté par la famille (en attente du relevé)")
    @PostMapping("/slips")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('payments.record')")
    public SlipDto slip(@Valid @RequestBody SlipRequest r) {
        String key = BankReconciliation.key(r.reference());
        if (key.isEmpty()) {
            throw new BadRequestException("Référence du bordereau illisible.");
        }
        if (slips.existsByBankAndReferenceKey(r.bank(), key)) {
            throw new BadRequestException("Ce bordereau a déjà été enregistré.");
        }
        BankSlip s = new BankSlip();
        s.setInvoice(get(invoices, r.invoiceId(), "Facture"));
        s.setBank(r.bank().trim());
        s.setReference(r.reference().trim());
        s.setReferenceKey(key);
        s.setAmount(r.amount());
        s.setPaidOn(r.paidOn());
        s.setPayerName(r.payerName());
        s.setRecordedBy(AuthenticatedAccount.require().id());
        return SlipDto.from(slips.save(s));
    }

    @GetMapping("/slips")
    @PreAuthorize("hasAuthority('billing.view')")
    public List<SlipDto> pendingSlips() {
        return slips.findByStatusOrderByPaidOn(SlipStatus.PENDING).stream().map(SlipDto::from).toList();
    }

    @Operation(summary = "Importer le relevé de la banque (CSV : date, référence, montant), puis rapprocher les bordereaux")
    @PostMapping(value = "/bank-statements", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('bank.reconcile')")
    public Map<String, Object> importStatement(@RequestParam String bank, @RequestParam MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.contains("�")) {
            text = new String(bytes, Charset.forName("windows-1252"));
        }
        return Map.of("import", this.bank.importCsv(bank.trim(), text), "match", this.bank.match());
    }

    @PostMapping("/bank-statements/text")
    @PreAuthorize("hasAuthority('bank.reconcile')")
    public Map<String, Object> importStatementText(@RequestParam String bank, @RequestBody String csv) {
        return Map.of("import", this.bank.importCsv(bank.trim(), csv), "match", this.bank.match());
    }

    @GetMapping("/bank-statements/unassigned")
    @PreAuthorize("hasAuthority('bank.reconcile')")
    public List<StatementLineDto> unassigned() {
        return lines.findByPaymentIsNullOrderByBookedOnDesc().stream()
                .map(l -> new StatementLineDto(l.getId(), l.getBank(), l.getBookedOn(), l.getReference(), l.getAmount(), l.getDescription())).toList();
    }

    @PostMapping("/bank-statements/{lineId}/assign")
    @PreAuthorize("hasAuthority('bank.reconcile')")
    public PaymentDto assign(@PathVariable UUID lineId, @RequestParam UUID invoiceId) {
        return PaymentDto.from(bank.assign(get(lines, lineId, "Ligne du relevé"), get(invoices, invoiceId, "Facture")));
    }

    // ---- reports

    @Operation(summary = "Retards de paiement : tranches échues non payées (informatif, aucun blocage)")
    @GetMapping("/arrears")
    @PreAuthorize("hasAuthority('billing.view')")
    public List<ArrearsRow> arrears(@RequestParam UUID yearId, @RequestParam(required = false) LocalDate on) {
        LocalDate day = on == null ? LocalDate.now() : on;
        var phones = new HashMap<UUID, String>();
        return invoices.findByEnrolmentAcademicYearId(yearId).stream().filter(i -> i.overdue(day).signum() > 0)
                .sorted(Comparator.comparing((Invoice i) -> i.overdue(day)).reversed())
                .map(i -> new ArrearsRow(i.getId(), i.getStudent().getId(), i.getStudent().fullName(), i.getEnrolment().getSchoolClass().getName(),
                        i.getTotal(), i.getPaid(), i.overdue(day), phones.computeIfAbsent(i.getStudent().getId(), this::familyPhone))).toList();
    }

    @Operation(summary = "Rapport financier du jour (encaissements par mode, situation de l'année)")
    /** Phone of the main contact, else of the first guardian who has one. */
    private String familyPhone(UUID studentId) {
        return studentGuardians.findByStudentId(studentId).stream()
                .sorted(Comparator.comparing((StudentGuardian l) -> !l.isPrimaryContact()))
                .map(l -> l.getGuardian().getPhone()).filter(p -> p != null && !p.isBlank()).findFirst().orElse(null);
    }

    @GetMapping("/daily-report")
    @PreAuthorize("hasAuthority('finance.reports')")
    public DailyReport daily(@RequestParam(required = false) LocalDate day) {
        LocalDate d = day == null ? LocalDate.now() : day;
        List<Payment> list = payments.findByPaidOnOrderByCreatedAt(d);
        Map<PaymentMethod, BigDecimal> byMethod = list.stream().collect(Collectors.groupingBy(Payment::getMethod,
                () -> new EnumMap<>(PaymentMethod.class), Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)));
        BigDecimal total = byMethod.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        var year = years.findFirstByCurrentTrue();
        List<Invoice> all = year.map(y -> invoices.findByEnrolmentAcademicYearId(y.getId())).orElse(List.of());
        BigDecimal billed = all.stream().map(Invoice::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal collected = all.stream().map(Invoice::getPaid).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new DailyReport(d, school.establishment().getCountry().getCurrencyCode(), total, byMethod, list.size(),
                list.stream().map(PaymentDto::from).toList(), slips.findByStatusOrderByPaidOn(SlipStatus.PENDING).size(), billed, collected,
                billed.subtract(collected));
    }
}

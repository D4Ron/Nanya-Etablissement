package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.numbering.DocumentNumbers;
import com.nanya.etablissement.finance.FinanceRepos.*;
import com.nanya.etablissement.school.Enrolment;
import com.nanya.etablissement.school.EnrolmentStatus;
import com.nanya.etablissement.school.FamilyNotifier;
import com.nanya.etablissement.school.SchoolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

/**
 * One invoice per pupil and year, built from the fee schedule (all levels, the pupil's level,
 * the pupil's programme). Fees added during the year go onto existing invoices. Late payers
 * are listed, never blocked.
 */
@Service
@RequiredArgsConstructor
public class BillingService {

    private final Fees fees;
    private final Invoices invoices;
    private final Payments payments;
    private final DocumentNumbers numbers;
    private final FamilyNotifier families;
    private final SchoolService school;

    @Transactional
    public Invoice invoiceFor(Enrolment enrolment) {
        Invoice invoice = invoices.findByEnrolmentId(enrolment.getId()).orElseGet(() -> {
            Invoice i = new Invoice();
            i.setEnrolment(enrolment);
            i.setStudent(enrolment.getStudent());
            i.setIssuedOn(LocalDate.now());
            i.setNumber(numbers.format("invoice", "FAC", 5));
            return i;
        });
        for (FeeItem fee : fees.findByAcademicYearIdOrderByDueOnAsc(enrolment.getAcademicYear().getId())) {
            if (fee.isMandatory() && applies(fee, enrolment) && invoice.getLines().stream().noneMatch(l -> l.getFeeItem() == fee)) {
                addLine(invoice, fee);
            }
        }
        return invoices.save(invoice);
    }

    /** A fee decided during the year is added to every invoice it applies to. */
    @Transactional
    public int spread(FeeItem fee) {
        int count = 0;
        for (Invoice invoice : invoices.findByEnrolmentAcademicYearId(fee.getAcademicYear().getId())) {
            if (invoice.getEnrolment().getStatus() == EnrolmentStatus.ACTIVE && applies(fee, invoice.getEnrolment())
                    && invoice.getLines().stream().noneMatch(l -> l.getFeeItem() != null && l.getFeeItem().getId().equals(fee.getId()))) {
                addLine(invoice, fee);
                count++;
            }
        }
        return count;
    }

    private boolean applies(FeeItem fee, Enrolment e) {
        boolean level = fee.getLevel() == null || fee.getLevel().getId().equals(e.getSchoolClass().getLevel().getId());
        boolean programme = fee.getProgrammeId() == null || fee.getProgrammeId().equals(e.getSchoolClass().getProgrammeId());
        return level && programme;
    }

    private void addLine(Invoice invoice, FeeItem fee) {
        InvoiceLine line = new InvoiceLine();
        line.setInvoice(invoice);
        line.setFeeItem(fee);
        line.setLabel(fee.getName());
        line.setAmount(fee.getAmount());
        line.setDueOn(fee.getDueOn());
        invoice.getLines().add(line);
        invoice.setTotal(invoice.getTotal().add(fee.getAmount()));
    }

    @Transactional
    public Payment record(Invoice invoice, BigDecimal amount, PaymentMethod method, String reference, String payer, LocalDate on) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("Montant invalide.");
        }
        if (amount.compareTo(invoice.balance()) > 0) {
            throw new BadRequestException("Le montant dépasse le reste à payer (" + format(invoice.balance()) + ").");
        }
        Payment p = new Payment();
        p.setInvoice(invoice);
        p.setReceiptNumber(numbers.format("receipt", "REC", 5));
        p.setAmount(amount);
        p.setMethod(method);
        p.setReference(reference);
        p.setPayerName(payer);
        p.setPaidOn(on == null ? LocalDate.now() : on);
        p.setReceivedBy(AuthenticatedAccount.current().map(AuthenticatedAccount::id).orElse(null));
        p = payments.save(p);
        invoice.setPaid(invoice.getPaid().add(amount));
        families.notify(invoice.getStudent(), "Nanya : paiement de " + format(amount) + " reçu pour " + invoice.getStudent().getFirstName()
                + " (reçu " + p.getReceiptNumber() + "). Reste à payer : " + format(invoice.balance()) + ".", "payment");
        return p;
    }

    public String format(BigDecimal amount) {
        var country = school.establishment().getCountry();
        NumberFormat f = NumberFormat.getIntegerInstance(Locale.FRANCE);
        f.setMaximumFractionDigits(country.getCurrencyDecimals());
        return f.format(Objects.requireNonNullElse(amount, BigDecimal.ZERO)).replace(' ', ' ').replace(' ', ' ') + " " + country.getCurrencySymbol();
    }
}

package com.nanya.etablissement.finance;

import com.nanya.etablissement.finance.FinanceRepos.Invoices;
import com.nanya.etablissement.finance.FinanceRepos.SettingsRepo;
import com.nanya.etablissement.finance.FinanceRepos.Waivers;
import com.nanya.etablissement.school.Repositories.Years;
import com.nanya.etablissement.school.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Where a pupil stands with the school fees of the current year, as a colour:
 *
 * <ul>
 *   <li><b>GREEN</b>: nothing unpaid is due within the warning window.</li>
 *   <li><b>YELLOW</b>: an instalment falls due within {@code warningDays}, or fell due less than
 *   {@code graceDays} ago.</li>
 *   <li><b>RED</b>: an instalment is unpaid more than {@code graceDays} after its due date.</li>
 * </ul>
 *
 * Payments go to the earliest instalments first. A red pupil is refused at the gate only when the
 * establishment chose to block access, and never while a director's waiver runs.
 */
@Service
@RequiredArgsConstructor
public class FeeStanding {

    public enum Level {GREEN, YELLOW, RED}

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Invoices invoices;
    private final SettingsRepo settingsRepo;
    private final Waivers waivers;
    private final Years years;
    private final BillingService billing;

    /**
     * @param overdue      unpaid amount already late (red part), 0 if none
     * @param overdueSince due date of the oldest late instalment
     * @param nextDue      next instalment not yet fully paid (date and what remains of it)
     * @param dueSoon      unpaid amount due within the warning window, late-within-grace included
     * @param waiverUntil  end of the running waiver, if any
     * @param accessAllowed false only when red, access blocking is on and no waiver runs
     */
    public record Standing(UUID studentId, String student, String matricule, String className, Level level,
                           BigDecimal balance, BigDecimal overdue, LocalDate overdueSince, BigDecimal dueSoon,
                           LocalDate nextDue, BigDecimal nextAmount, LocalDate waiverUntil, String waiverReason,
                           boolean accessAllowed, String message) {
    }

    /** The defaults until someone changes them: reading never writes, so it also works on the standby database. */
    @Transactional(readOnly = true)
    public FinanceSettings settings() {
        return settingsRepo.findFirstBy().orElseGet(FinanceSettings::new);
    }

    @Transactional
    public FinanceSettings save(FinanceSettings settings) {
        return settingsRepo.save(settings);
    }

    /** Every pupil invoiced this year. */
    @Transactional
    public List<Standing> all(LocalDate today) {
        var year = years.findFirstByCurrentTrue();
        if (year.isEmpty()) {
            return List.of();
        }
        FinanceSettings s = settings();
        Map<UUID, FeeWaiver> running = new HashMap<>();
        waivers.findByUntilOnGreaterThanEqual(today).forEach(w -> running.merge(w.getStudent().getId(), w,
                (a, b) -> a.getUntilOn().isAfter(b.getUntilOn()) ? a : b));
        return invoices.findByEnrolmentAcademicYearId(year.get().getId()).stream()
                .map(i -> compute(i.getStudent(), i, s, running.get(i.getStudent().getId()), today))
                .sorted(Comparator.comparing((Standing x) -> x.level().ordinal()).reversed().thenComparing(Standing::student))
                .toList();
    }

    /** One pupil (green when not invoiced this year). */
    @Transactional
    public Standing of(Student student, LocalDate today) {
        FinanceSettings s = settings();
        var year = years.findFirstByCurrentTrue();
        Invoice invoice = year.flatMap(y -> invoices.findByStudentIdOrderByIssuedOnDesc(student.getId()).stream()
                .filter(i -> i.getEnrolment().getAcademicYear().getId().equals(y.getId())).findFirst()).orElse(null);
        FeeWaiver waiver = waivers.findByStudentIdAndUntilOnGreaterThanEqualOrderByUntilOnDesc(student.getId(), today).stream()
                .findFirst().orElse(null);
        return compute(student, invoice, s, waiver, today);
    }

    private Standing compute(Student student, Invoice invoice, FinanceSettings s, FeeWaiver waiver, LocalDate today) {
        String className = invoice == null ? null : invoice.getEnrolment().getSchoolClass().getName();
        if (invoice == null) {
            return new Standing(student.getId(), student.fullName(), student.getMatricule(), null, Level.GREEN, BigDecimal.ZERO,
                    BigDecimal.ZERO, null, BigDecimal.ZERO, null, null, waiverUntil(waiver), waiverReason(waiver), true,
                    "Aucune facture cette année");
        }
        LocalDate redBefore = today.minusDays(Math.max(0, s.getGraceDays()));
        LocalDate warnUntil = today.plusDays(Math.max(0, s.getWarningDays()));

        BigDecimal credit = invoice.getPaid();
        BigDecimal overdue = BigDecimal.ZERO, dueSoon = BigDecimal.ZERO, nextAmount = null;
        LocalDate overdueSince = null, nextDue = null;
        List<InvoiceLine> lines = new ArrayList<>(invoice.getLines());
        lines.sort(Comparator.comparing(l -> l.getDueOn() == null ? invoice.getIssuedOn() : l.getDueOn(),
                Comparator.nullsFirst(Comparator.naturalOrder())));
        for (InvoiceLine l : lines) {
            BigDecimal covered = credit.min(l.getAmount()).max(BigDecimal.ZERO);
            credit = credit.subtract(covered);
            BigDecimal open = l.getAmount().subtract(covered);
            if (open.signum() <= 0) {
                continue;
            }
            LocalDate due = l.getDueOn() == null ? (invoice.getIssuedOn() == null ? today : invoice.getIssuedOn()) : l.getDueOn();
            if (nextDue == null) {
                nextDue = due;
                nextAmount = open;
            }
            if (due.isBefore(redBefore)) {
                overdue = overdue.add(open);
                if (overdueSince == null) {
                    overdueSince = due;
                }
            } else if (!due.isAfter(warnUntil)) {
                dueSoon = dueSoon.add(open);
            }
        }

        Level level = overdue.signum() > 0 ? Level.RED : dueSoon.signum() > 0 ? Level.YELLOW : Level.GREEN;
        boolean waived = waiver != null;
        boolean allowed = level != Level.RED || !s.isBlockAccess() || waived;
        String message = switch (level) {
            case GREEN -> nextDue == null ? "À jour, tout est payé" : "À jour ; prochaine échéance le " + DAY.format(nextDue);
            case YELLOW -> "Échéance de " + billing.format(dueSoon) + " le " + DAY.format(nextDue);
            case RED -> "En retard de " + billing.format(overdue) + " depuis le " + DAY.format(overdueSince)
                    + (waived ? " ; dérogation jusqu'au " + DAY.format(waiver.getUntilOn()) : "");
        };
        return new Standing(student.getId(), student.fullName(), student.getMatricule(), className, level, invoice.balance(),
                overdue, overdueSince, dueSoon, nextDue, nextAmount, waiverUntil(waiver), waiverReason(waiver), allowed, message);
    }

    private static LocalDate waiverUntil(FeeWaiver w) {
        return w == null ? null : w.getUntilOn();
    }

    private static String waiverReason(FeeWaiver w) {
        return w == null ? null : w.getReason();
    }
}

package com.nanya.etablissement.finance;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class FinanceRepos {
    private FinanceRepos() {
    }

    public interface Fees extends JpaRepository<FeeItem, UUID> {
        @EntityGraph(attributePaths = "level")
        List<FeeItem> findByAcademicYearIdOrderByDueOnAsc(UUID yearId);
    }

    public interface Invoices extends JpaRepository<Invoice, UUID> {
        Optional<Invoice> findByEnrolmentId(UUID enrolmentId);

        @EntityGraph(attributePaths = {"lines", "enrolment", "enrolment.schoolClass"})
        List<Invoice> findByStudentIdOrderByIssuedOnDesc(UUID studentId);

        @EntityGraph(attributePaths = {"student", "lines", "enrolment", "enrolment.schoolClass"})
        List<Invoice> findByEnrolmentAcademicYearId(UUID yearId);

        Optional<Invoice> findByNumber(String number);
    }

    public interface Payments extends JpaRepository<Payment, UUID> {
        @EntityGraph(attributePaths = {"invoice", "invoice.student"})
        List<Payment> findByPaidOnOrderByCreatedAt(LocalDate day);

        @EntityGraph(attributePaths = {"invoice", "invoice.student"})
        List<Payment> findByPaidOnBetweenOrderByPaidOn(LocalDate from, LocalDate to);

        List<Payment> findByInvoiceIdOrderByPaidOn(UUID invoiceId);
    }

    public interface StatementLines extends JpaRepository<BankStatementLine, UUID> {
        Optional<BankStatementLine> findByFingerprint(String fingerprint);

        List<BankStatementLine> findByBankAndReferenceKey(String bank, String key);

        @Query("select count(l) > 0 from BankStatementLine l where l.bank = ?1 and l.bookedOn >= ?2")
        boolean coversFrom(String bank, LocalDate day);

        List<BankStatementLine> findByPaymentIsNullOrderByBookedOnDesc();
    }

    public interface Slips extends JpaRepository<BankSlip, UUID> {
        @EntityGraph(attributePaths = {"invoice", "invoice.student"})
        List<BankSlip> findByStatusOrderByPaidOn(SlipStatus status);

        boolean existsByBankAndReferenceKey(String bank, String key);
    }

    public interface SettingsRepo extends JpaRepository<FinanceSettings, UUID> {
        Optional<FinanceSettings> findFirstBy();
    }

    public interface Waivers extends JpaRepository<FeeWaiver, UUID> {
        List<FeeWaiver> findByStudentIdAndUntilOnGreaterThanEqualOrderByUntilOnDesc(UUID studentId, LocalDate on);

        @EntityGraph(attributePaths = "student")
        List<FeeWaiver> findByUntilOnGreaterThanEqual(LocalDate on);

        List<FeeWaiver> findByStudentId(UUID studentId);
    }
}

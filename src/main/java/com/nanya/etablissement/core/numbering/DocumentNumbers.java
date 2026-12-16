package com.nanya.etablissement.core.numbering;

import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.Optional;
import java.util.UUID;

/**
 * Gap-free numbers per establishment, type and year: matricules (NY-2027-0042), invoices
 * (FAC-2027-00012), receipts, admission references. Two cashiers never get the same number.
 */
@Service
@RequiredArgsConstructor
public class DocumentNumbers {

    public interface Sequences extends JpaRepository<DocumentSequence, UUID> {
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<DocumentSequence> findByTypeAndYear(String type, int year);
    }

    private final Sequences sequences;

    @Transactional(propagation = Propagation.MANDATORY)
    public long next(String type, int year) {
        DocumentSequence sequence = sequences.findByTypeAndYear(type, year)
                .orElseGet(() -> sequences.saveAndFlush(new DocumentSequence(type, year)));
        sequence.setLastNumber(sequence.getLastNumber() + 1);
        return sequence.getLastNumber();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String format(String type, String prefix, int digits) {
        int year = Year.now().getValue();
        return String.format("%s-%d-%0" + digits + "d", prefix, year, next(type, year));
    }
}

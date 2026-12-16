package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "invoices")
public class Invoice extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Enrolment enrolment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    @Column(nullable = false, length = 32)
    private String number;
    private LocalDate issuedOn;
    private BigDecimal total = BigDecimal.ZERO;
    private BigDecimal paid = BigDecimal.ZERO;
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dueOn ASC")
    private List<InvoiceLine> lines = new ArrayList<>();

    public BigDecimal balance() {
        return total.subtract(paid);
    }

    /** What should have been paid by this date (instalments due), minus what was paid. */
    public BigDecimal overdue(LocalDate on) {
        BigDecimal due = lines.stream().filter(l -> l.getDueOn() == null || !l.getDueOn().isAfter(on))
                .map(InvoiceLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return due.subtract(paid).max(BigDecimal.ZERO);
    }
}

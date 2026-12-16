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


@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "bank_statement_lines")
public class BankStatementLine extends TenantOwned {

    @Column(nullable = false)
    private String bank;
    private LocalDate bookedOn;
    private String reference;
    /** Letters and digits only, upper case: how slips are matched. */
    private String referenceKey;
    @Column(nullable = false)
    private BigDecimal amount;
    private String description;
    /** The same file imported twice adds nothing. */
    @Column(nullable = false, length = 64)
    private String fingerprint;
    @ManyToOne(fetch = FetchType.LAZY)
    private Payment payment;
}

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
@Table(name = "bank_slips")
public class BankSlip extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Invoice invoice;
    @Column(nullable = false)
    private String bank;
    @Column(nullable = false)
    private String reference;
    @Column(nullable = false)
    private String referenceKey;
    @Column(nullable = false)
    private BigDecimal amount;
    private LocalDate paidOn;
    private String payerName;
    @Enumerated(EnumType.STRING)
    private SlipStatus status = SlipStatus.PENDING;
    /** Why it could not be confirmed yet. */
    private String issue;
    @ManyToOne(fetch = FetchType.LAZY)
    private Payment payment;
    private UUID recordedBy;
}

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
@Table(name = "payments")
public class Payment extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Invoice invoice;
    @Column(nullable = false, length = 32)
    private String receiptNumber;
    @Column(nullable = false)
    private BigDecimal amount;
    private LocalDate paidOn;
    @Enumerated(EnumType.STRING)
    private PaymentMethod method;
    /** Mobile Money transaction id, bank slip number, cheque number. */
    private String reference;
    private String payerName;
    private UUID receivedBy;
}

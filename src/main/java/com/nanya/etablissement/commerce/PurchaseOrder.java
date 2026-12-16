package com.nanya.etablissement.commerce;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** An order for an offer. Paid online (Mobile Money / card) or free (trial). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder extends BaseEntity {
    @Column(nullable = false, unique = true, length = 32)
    private String number;
    @Column(nullable = false)
    private UUID accountId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Offer offer;
    /** Establishment offers: the establishment being equipped. */
    private UUID establishmentId;
    /** Who gets the access, when a parent buys for a child (null: the buyer). */
    private UUID beneficiaryAccountId;
    @Column(length = 2)
    private String countryCode;
    @Column(length = 3)
    private String currency;
    @Column(precision = 14, scale = 2)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;
    private Instant paidAt;
    private UUID onlinePaymentId;

    public enum Status {
        PENDING, PAID, CANCELLED
    }
}

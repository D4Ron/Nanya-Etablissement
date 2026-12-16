package com.nanya.etablissement.core.payments;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A payment made online (Mobile Money, card) for something: a school invoice (finance) or a
 * NECE order (commerce). Not establishment-owned: webhooks arrive without an establishment.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "online_payments")
public class OnlinePayment extends BaseEntity {
    private UUID establishmentId;
    @Column(nullable = false, length = 20)
    private String purpose;
    @Column(nullable = false)
    private UUID purposeId;
    private UUID accountId;
    @Column(nullable = false, length = 20)
    private String provider;
    private String providerReference;
    @Column(nullable = false)
    private BigDecimal amount;
    @Column(nullable = false, length = 3)
    private String currency;
    private String phone;
    /** pending, approved, declined, canceled, failed. */
    @Column(length = 10)
    private String status = "pending";
    /** Set once the purpose has been credited (idempotent webhooks). */
    private boolean applied;
}

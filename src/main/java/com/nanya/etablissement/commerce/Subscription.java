package com.nanya.etablissement.commerce;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** A right of access for a period: a learner to NECE products, or an establishment to modules. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "subscriptions")
public class Subscription extends BaseEntity {
    /** Null for an establishment subscription. */
    private UUID accountId;
    private UUID establishmentId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Offer offer;
    private UUID orderId;
    private String products;
    private String modules;
    @Column(nullable = false)
    private Instant startsAt;
    @Column(nullable = false)
    private Instant endsAt;
    private Instant expiredAt;

    public boolean activeAt(Instant t) {
        return !t.isBefore(startsAt) && t.isBefore(endsAt);
    }
}

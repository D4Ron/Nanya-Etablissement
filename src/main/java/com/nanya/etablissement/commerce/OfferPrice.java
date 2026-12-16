package com.nanya.etablissement.commerce;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** The price of an offer in one country (multi-country: FCFA in Togo, BIF in Burundi...). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "offer_prices")
public class OfferPrice extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Offer offer;
    @Column(nullable = false, length = 2)
    private String countryCode;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
}

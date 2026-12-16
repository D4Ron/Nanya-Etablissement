package com.nanya.etablissement.commerce;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** Something sold: a NECE subscription (one or several products), a family pack, or modules for an establishment. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "offers")
public class Offer extends BaseEntity {
    @Column(nullable = false, unique = true, length = 40)
    private String code;
    @Column(nullable = false)
    private String name;
    @Column(length = 2000)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Audience audience = Audience.LEARNER;
    /** NECE products opened by the offer, comma-separated: SCHOOL,LANGUES... */
    private String products;
    /** Establishment offers: modules switched on, comma-separated: SCHOOL,ACADEMICS,FINANCE... */
    private String modules;
    /** Number of learners covered (family packs). */
    private int seats = 1;
    private int durationDays = 30;
    private boolean active = true;
    @OneToMany(mappedBy = "offer", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OfferPrice> prices = new ArrayList<>();

    public enum Audience {
        LEARNER, FAMILY, ESTABLISHMENT
    }

    public Optional<OfferPrice> priceIn(String countryCode) {
        return prices.stream().filter(p -> p.getCountryCode().equals(countryCode)).findFirst();
    }

    public Set<String> productSet() {
        return split(products);
    }

    public Set<String> moduleSet() {
        return split(modules);
    }

    static Set<String> split(String s) {
        Set<String> out = new LinkedHashSet<>();
        if (s != null) {
            for (String p : s.split(",")) {
                if (!p.isBlank()) {
                    out.add(p.trim());
                }
            }
        }
        return out;
    }
}

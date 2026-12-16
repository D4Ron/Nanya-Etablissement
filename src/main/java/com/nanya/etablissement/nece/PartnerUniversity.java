package com.nanya.etablissement.nece;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A university or school that runs programmes on Nanya University and co-signs certificates. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "partner_universities")
public class PartnerUniversity extends BaseEntity {
    @Column(nullable = false)
    private String name;
    @Column(length = 2)
    private String countryCode;
    private String city;
    private String website;
    private String signatoryName;
    private String signatoryTitle;
    /** Accounts (platform role PARTNER_UNIVERSITY) that manage this partner, comma-separated ids. */
    @Column(length = 2000)
    private String managerIds;
    private boolean active = true;

    public boolean managedBy(UUID account) {
        return managerIds != null && managerIds.contains(account.toString());
    }
}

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

/** A job, internship, scholarship or competition published on Nanya Success. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "opportunities")
public class Opportunity extends BaseEntity {
    @Column(nullable = false)
    private String title;
    @Enumerated(EnumType.STRING)
    private OpportunityKind kind = OpportunityKind.JOB;
    private String organisation;
    @Column(length = 2)
    private String countryCode;
    private String city;
    /** Field, as in the orientation map: informatique, sante, gestion... */
    private String field;
    /** Comma-separated skills wanted. */
    @Column(length = 1000)
    private String skills;
    @Column(length = 4000)
    private String description;
    private LocalDate deadline;
    private String url;
    private UUID publishedBy;
    private boolean published = true;
}

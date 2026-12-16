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

/** A parent following a learner on the NECE platforms (parent space). The learner confirms with a code. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "family_links")
public class FamilyLink extends BaseEntity {
    @Column(nullable = false)
    private UUID parentAccountId;
    @Column(nullable = false)
    private UUID learnerAccountId;
    @Column(length = 8)
    private String code;
    private Instant confirmedAt;
}

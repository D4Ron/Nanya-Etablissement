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

/** A revision plan before an exam or competition, built from the learner's weakest topics. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "revision_plans")
public class RevisionPlan extends BaseEntity {
    @Column(nullable = false)
    private UUID accountId;
    @Column(nullable = false)
    private String title;
    private LocalDate examDate;
    /** JSON list of {day, topic, accuracy}. */
    @Column(length = 20000)
    private String days;
}

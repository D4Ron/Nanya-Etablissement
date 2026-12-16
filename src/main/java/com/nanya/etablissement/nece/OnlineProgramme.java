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

/** A certifying online programme: a set of courses and a final exam. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "online_programmes")
public class OnlineProgramme extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    private PartnerUniversity partner;
    @Column(nullable = false)
    private String title;
    @Column(length = 4000)
    private String description;
    private String field;
    private Integer durationWeeks;
    /** Comma-separated course ids, in order. */
    @Column(length = 4000)
    private String courseIds;
    /** The exam to pass to be certified. */
    private UUID finalQuizId;
    private boolean published;
}

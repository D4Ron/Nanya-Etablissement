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

/** A learner enrolled on an online programme. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "programme_enrolments")
public class ProgrammeEnrolment extends BaseEntity {
    @Column(nullable = false)
    private UUID accountId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private OnlineProgramme programme;
    private Instant completedAt;
    @Column(length = 32)
    private String certificateNumber;
}

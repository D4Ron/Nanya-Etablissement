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

/** A paid mission posted for learners and graduates (freelancing space). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "freelance_missions")
public class FreelanceMission extends BaseEntity {
    @Column(nullable = false)
    private String title;
    @Column(length = 4000)
    private String description;
    @Column(length = 1000)
    private String skills;
    @Column(precision = 14, scale = 2)
    private BigDecimal budget;
    @Column(length = 3)
    private String currency;
    private LocalDate deadline;
    @Column(nullable = false)
    private UUID postedBy;
    @Enumerated(EnumType.STRING)
    private MissionStatus status = MissionStatus.OPEN;
    private UUID assignedTo;
}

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

/** A learner applying to a freelance mission. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "mission_applications")
public class MissionApplication extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private FreelanceMission mission;
    @Column(nullable = false)
    private UUID accountId;
    @Column(length = 4000)
    private String message;
    @Column(precision = 14, scale = 2)
    private BigDecimal proposedAmount;
    /** PENDING, ACCEPTED, DECLINED. */
    @Column(length = 10)
    private String status = "PENDING";
}

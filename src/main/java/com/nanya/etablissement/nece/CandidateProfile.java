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

/** The learner's profile for recruiters and opportunity matching. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile extends BaseEntity {
    @Column(nullable = false, unique = true)
    private UUID accountId;
    private String headline;
    private String field;
    @Column(length = 1000)
    private String skills;
    @Column(length = 2)
    private String countryCode;
    private String city;
    private String cvUrl;
    /** RIASEC code from the latest orientation test (e.g. "ISA"). */
    @Column(length = 6)
    private String orientationCode;
    /** Recruiters see the profile only when the learner allows it. */
    private boolean visibleToRecruiters;
}

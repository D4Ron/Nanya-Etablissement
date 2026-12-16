package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "assessments")
public class Assessment extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private TeachingAssignment assignment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicPeriod period;
    @Column(nullable = false)
    private String title;
    @Enumerated(EnumType.STRING)
    private AssessmentType type = AssessmentType.EXAM;
    private LocalDate heldOn;
    private BigDecimal maxScore = BigDecimal.valueOf(20);
    private BigDecimal weight = BigDecimal.ONE;
    /** Families see the marks once published; it cannot be unpublished. */
    private Instant publishedAt;
}

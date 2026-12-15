package com.nanya.platform.university;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.platform.school.AcademicPeriod;
import com.nanya.platform.school.Enrolment;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "semester_results")
public class SemesterResult extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Enrolment enrolment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicPeriod period;
    private BigDecimal average;
    private int creditsEarned;
    private int creditsTotal;
    private boolean validated;
    /** JSON: per UE {code, average, credits, status}. Kept for good. */
    @Column(length = 8000)
    private String units;
    private UUID closedBy;
}

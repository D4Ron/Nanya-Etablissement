package com.nanya.platform.academics;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import com.nanya.platform.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "year_decisions")
public class YearDecision extends TenantOwned {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private Enrolment enrolment;
    private BigDecimal annualAverage;
    @Column(name = "class_rank")
    private Integer rank;
    @Enumerated(EnumType.STRING)
    private DecisionType decision = DecisionType.PENDING;
    private String notes;
    private UUID decidedBy;
}

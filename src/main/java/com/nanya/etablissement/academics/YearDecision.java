package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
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

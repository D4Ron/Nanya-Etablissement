package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;


@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "fee_items")
public class FeeItem extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicYear academicYear;
    /** Null: every level. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Level level;
    /** University: only this programme. */
    private UUID programmeId;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private BigDecimal amount;
    /** Instalment due date. */
    private LocalDate dueOn;
    private boolean mandatory = true;
    /** The decision that set the fee (raised during the year, internship fees...). */
    private String decisionRef;
}

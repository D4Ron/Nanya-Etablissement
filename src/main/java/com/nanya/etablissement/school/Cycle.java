package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "cycles")
public class Cycle extends TenantOwned {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CycleType type;
    @Column(nullable = false)
    private String name;
    @Enumerated(EnumType.STRING)
    private PeriodType periodType = PeriodType.TRIMESTER;
    private int position;
}

package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "teaching_assignments")
public class TeachingAssignment extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private SchoolClass schoolClass;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Subject subject;
    @ManyToOne(fetch = FetchType.LAZY)
    private StaffProfile teacher;
    private BigDecimal weeklyHours;
}

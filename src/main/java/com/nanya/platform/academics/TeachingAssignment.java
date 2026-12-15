package com.nanya.platform.academics;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import com.nanya.platform.school.*;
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

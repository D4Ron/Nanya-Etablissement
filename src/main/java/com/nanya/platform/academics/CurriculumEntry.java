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
@Table(name = "curriculum_entries")
public class CurriculumEntry extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Level level;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Subject subject;
    private BigDecimal coefficient = BigDecimal.ONE;
    /** LMD: credits of this element. */
    private Integer credits;
    private BigDecimal weeklyHours;
    /** LMD: the teaching unit (UE) this subject belongs to. */
    private UUID teachingUnitId;
}

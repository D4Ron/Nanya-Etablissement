package com.nanya.platform.university;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.platform.school.Level;
import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "teaching_units")
public class TeachingUnit extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Level level;
    /** Semester of the year: 1 or 2. */
    private int semester = 1;
    @Column(nullable = false)
    private String code;
    @Column(nullable = false)
    private String name;
    private int credits;
    /** Below this UE average, no compensation. */
    private BigDecimal eliminatoryMark = BigDecimal.valueOf(7);
}

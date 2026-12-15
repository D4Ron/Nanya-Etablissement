package com.nanya.platform.school;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "academic_periods")
public class AcademicPeriod extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicYear academicYear;
    @Enumerated(EnumType.STRING)
    private PeriodType type;
    private int position;
    @Column(nullable = false)
    private String name;
    private LocalDate startsOn;
    private LocalDate endsOn;
}

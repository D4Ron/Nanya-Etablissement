package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.etablissement.core.org.Campus;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "school_classes")
public class SchoolClass extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicYear academicYear;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Level level;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Campus campus;
    @ManyToOne(fetch = FetchType.LAZY)
    private Room room;
    /** University programme (filière), when the University module is on. */
    private UUID programmeId;
    @Column(nullable = false)
    private String name;
    private Integer capacity;
}

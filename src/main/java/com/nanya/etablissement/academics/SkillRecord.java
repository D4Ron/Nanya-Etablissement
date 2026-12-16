package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "skill_records")
public class SkillRecord extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicPeriod period;
    @Enumerated(EnumType.STRING)
    private SkillDomain domain;
    @Column(nullable = false)
    private String skill;
    @Enumerated(EnumType.STRING)
    private SkillLevel level;
    private String comment;
    private UUID recordedBy;
}

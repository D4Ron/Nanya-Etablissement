package com.nanya.etablissement.university;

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
@Table(name = "programmes")
public class Programme extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Department department;
    @Column(nullable = false)
    private String name;
    private String code;
    @Enumerated(EnumType.STRING)
    private Track track = Track.LICENCE;
    private int durationYears = 3;
    /** "Diplôme d'État avec 50 % au moins" etc. */
    private String admissionRequirement;
}

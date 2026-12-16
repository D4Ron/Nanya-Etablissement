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
@Table(name = "levels")
public class Level extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Cycle cycle;
    @Column(nullable = false)
    private String name;
    private String code;
    private int position;
    /** Last level of its cycle: a pass means the pupil graduates. */
    private boolean finalLevel;
}

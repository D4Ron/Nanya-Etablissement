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
@Table(name = "departments")
public class Department extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Faculty faculty;
    @Column(nullable = false)
    private String name;
}

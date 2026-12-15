package com.nanya.platform.university;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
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

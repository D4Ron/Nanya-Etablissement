package com.nanya.platform.school;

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
@Table(name = "required_documents")
public class RequiredDocument extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY)
    private Cycle cycle;
    @Column(nullable = false)
    private String name;
    private boolean mandatory = true;
}

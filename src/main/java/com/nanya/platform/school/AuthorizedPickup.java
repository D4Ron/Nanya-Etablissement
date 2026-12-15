package com.nanya.platform.school;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "authorized_pickups")
public class AuthorizedPickup extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    @Column(nullable = false)
    private String fullName;
    private String relationship;
    private String phone;
    private String idDocumentType;
    private String idDocumentNumber;
    private LocalDate validUntil;
    private UUID verifiedBy;
}

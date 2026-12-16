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
@Table(name = "student_guardians")
public class StudentGuardian extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Guardian guardian;
    @Enumerated(EnumType.STRING)
    private GuardianRelationship relationship = GuardianRelationship.OTHER;
    private boolean primaryContact;
    private boolean payer;
    private boolean canPickUp = true;
}

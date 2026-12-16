package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.etablissement.core.identity.Account;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "guardians")
public class Guardian extends TenantOwned {

    /** The parent account (parent space), linked by phone number. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Account account;
    @Column(nullable = false)
    private String firstName;
    @Column(nullable = false)
    private String lastName;
    @Column(nullable = false, length = 20)
    private String phone;
    private String phoneAlt;
    private String email;
    private String profession;
    private String address;

    public String fullName() {
        return firstName + " " + lastName;
    }
}

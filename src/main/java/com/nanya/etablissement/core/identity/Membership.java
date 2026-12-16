package com.nanya.etablissement.core.identity;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.BaseEntity;
import com.nanya.etablissement.core.org.Establishment;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** "This account is the secretary of this establishment." */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "memberships", uniqueConstraints = @UniqueConstraint(columnNames = {"account_id", "establishment_id", "role"}))
public class Membership extends BaseEntity {

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Account account;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Establishment establishment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    private boolean active = true;

    public Membership(Account account, Establishment establishment, Role role) {
        this.account = account;
        this.establishment = establishment;
        this.role = role;
    }
}

package com.nanya.etablissement.core.admin;

import com.nanya.etablissement.core.common.BaseEntity;
import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.org.Establishment;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * An account made administrator: attached to exactly one establishment, for chosen areas. Never the whole
 * group: that is the super administrator, who is attached to none.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "admin_grants")
public class AdminGrant extends BaseEntity {

    @OneToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private Account account;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "admin_grant_domains", joinColumns = @JoinColumn(name = "grant_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "domain")
    private Set<AdminDomain> domains = EnumSet.noneOf(AdminDomain.class);

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "establishment_id", nullable = false)
    private Establishment establishment;

    private String note;

    private UUID grantedBy;

    public AdminGrant(Account account) {
        this.account = account;
    }

    public boolean covers(UUID establishmentId) {
        return establishment.getId().equals(establishmentId);
    }
}

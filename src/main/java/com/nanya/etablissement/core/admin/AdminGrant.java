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
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** An account made administrator: where (establishments) and of what (areas). Group-wide, not per establishment. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "admin_grants")
public class AdminGrant extends BaseEntity {

    @OneToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private Account account;

    /** Every establishment of the group, including those created later. */
    private boolean allEstablishments;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "admin_grant_domains", joinColumns = @JoinColumn(name = "grant_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "domain")
    private Set<AdminDomain> domains = EnumSet.noneOf(AdminDomain.class);

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "admin_grant_establishments", joinColumns = @JoinColumn(name = "grant_id"),
            inverseJoinColumns = @JoinColumn(name = "establishment_id"))
    private Set<Establishment> establishments = new HashSet<>();

    private String note;

    private UUID grantedBy;

    public AdminGrant(Account account) {
        this.account = account;
    }

    public boolean covers(UUID establishmentId) {
        return allEstablishments || establishments.stream().anyMatch(e -> e.getId().equals(establishmentId));
    }
}

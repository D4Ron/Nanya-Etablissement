package com.nanya.etablissement.core.admin;

import com.nanya.etablissement.core.identity.PermissionRegistry;
import com.nanya.etablissement.core.org.Establishment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Who is an administrator, where, and which permissions that gives them. */
@Component
public class Administrators {

    public interface Repo extends JpaRepository<AdminGrant, UUID> {
        Optional<AdminGrant> findByAccountId(UUID accountId);

        boolean existsByAccountId(UUID accountId);
    }

    private final Repo grants;
    private final PermissionRegistry registry;

    public Administrators(Repo grants, PermissionRegistry registry) {
        this.grants = grants;
        this.registry = registry;
    }

    @Transactional(readOnly = true)
    public Optional<AdminGrant> of(UUID accountId) {
        return grants.findByAccountId(accountId);
    }

    public boolean isAdministrator(UUID accountId) {
        return grants.existsByAccountId(accountId);
    }

    /** The permissions an administrator has in this establishment; empty when they are not attached to it. */
    public Set<String> permissions(AdminGrant grant, UUID establishmentId) {
        if (grant == null || !grant.covers(establishmentId)) {
            return Set.of();
        }
        return permissions(grant.getDomains());
    }

    public Set<String> permissions(Set<AdminDomain> domains) {
        Set<String> existing = registry.all().keySet();
        Set<String> out = new TreeSet<>(AdminDomain.BASE);
        domains.forEach(d -> out.addAll(d.permissions(existing)));
        out.retainAll(existing);
        return out;
    }

    /** The administrator's establishment, unless it has been closed. */
    public Optional<Establishment> place(AdminGrant grant) {
        return Optional.of(grant.getEstablishment()).filter(Establishment::isActive);
    }
}

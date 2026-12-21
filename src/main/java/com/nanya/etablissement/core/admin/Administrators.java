package com.nanya.etablissement.core.admin;

import com.nanya.etablissement.core.identity.PermissionRegistry;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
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
    private final EstablishmentRepository establishments;
    private final PermissionRegistry registry;

    public Administrators(Repo grants, EstablishmentRepository establishments, PermissionRegistry registry) {
        this.grants = grants;
        this.establishments = establishments;
        this.registry = registry;
    }

    @Transactional(readOnly = true)
    public Optional<AdminGrant> of(UUID accountId) {
        return grants.findByAccountId(accountId);
    }

    public boolean isAdministrator(UUID accountId) {
        return grants.existsByAccountId(accountId);
    }

    /** The permissions an administrator has in this establishment; empty when it is outside their scope. */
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

    /** Active establishments in the administrator's scope, by name. */
    @Transactional(readOnly = true)
    public List<Establishment> scope(AdminGrant grant) {
        List<Establishment> list = grant.isAllEstablishments() ? establishments.findAll() : List.copyOf(grant.getEstablishments());
        return list.stream().filter(Establishment::isActive).sorted(Comparator.comparing(Establishment::getName)).toList();
    }
}

package com.nanya.etablissement.core.identity;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    @EntityGraph(attributePaths = {"establishment", "establishment.country", "establishment.modules"})
    List<Membership> findByAccountIdAndActiveTrue(UUID accountId);

    List<Membership> findByAccountIdAndEstablishmentIdAndActiveTrue(UUID accountId, UUID establishmentId);

    @EntityGraph(attributePaths = {"account"})
    List<Membership> findByEstablishmentIdOrderByAccountNameAsc(UUID establishmentId);

    Optional<Membership> findByAccountIdAndEstablishmentIdAndRole(UUID accountId, UUID establishmentId, Role role);

    @EntityGraph(attributePaths = {"account"})
    Optional<Membership> findByIdAndEstablishmentId(UUID id, UUID establishmentId);
}

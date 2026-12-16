package com.nanya.etablissement.core.org;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EstablishmentRepository extends JpaRepository<Establishment, UUID> {
    Optional<Establishment> findBySlug(String slug);

    boolean existsBySlug(String slug);
}

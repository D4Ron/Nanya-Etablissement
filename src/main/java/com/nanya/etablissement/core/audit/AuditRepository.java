package com.nanya.etablissement.core.audit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditRepository extends JpaRepository<AuditEntry, UUID> {
    List<AuditEntry> findByEstablishmentIdOrderByCreatedAtDesc(UUID establishmentId, Pageable page);

    List<AuditEntry> findByEstablishmentIdAndEntityTypeOrderByCreatedAtDesc(UUID establishmentId, String entityType, Pageable page);
}

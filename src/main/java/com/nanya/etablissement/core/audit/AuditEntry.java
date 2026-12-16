package com.nanya.etablissement.core.audit;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** One line of the audit log. Written by AuditService with plain SQL; read-only here. */
@Getter
@Immutable
@Entity
@Table(name = "audit_log")
public class AuditEntry {

    @Id
    private UUID id;

    private UUID establishmentId;
    private UUID accountId;

    @Column(length = 16)
    private String event;

    @Column(length = 80)
    private String entityType;

    @Column(length = 64)
    private String entityId;

    /** JSON: {"field": [before, after]}. */
    @Column(length = 20000)
    private String changes;

    @Column(length = 45)
    private String ip;

    private Instant createdAt;
}

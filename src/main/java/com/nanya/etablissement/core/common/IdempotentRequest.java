package com.nanya.etablissement.core.common;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** The first answer to a write sent with an {@code Idempotency-Key}, replayed if the same key comes again. */
@Entity
@Table(name = "idempotent_requests")
@Getter
@Setter
@NoArgsConstructor
public class IdempotentRequest {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "idem_key", nullable = false, length = 80)
    private String key;

    @Column(nullable = false, length = 10)
    private String method;

    @Column(nullable = false, length = 300)
    private String path;

    @Column(nullable = false)
    private int status;

    @Column(name = "content_type", length = 120)
    private String contentType;

    @Column(columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}

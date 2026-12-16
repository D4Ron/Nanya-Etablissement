package com.nanya.etablissement.core.notify;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InboxRepository extends JpaRepository<InboxItem, UUID> {

    List<InboxItem> findByAccountIdOrderByCreatedAtDesc(UUID accountId, Pageable page);

    List<InboxItem> findByAccountIdAndReadAtIsNullOrderByCreatedAtDesc(UUID accountId, Pageable page);

    long countByAccountIdAndReadAtIsNull(UUID accountId);

    Optional<InboxItem> findByIdAndAccountId(UUID id, UUID accountId);

    @Modifying
    @Query("update InboxItem i set i.readAt = :at where i.accountId = :account and i.readAt is null")
    int markAllRead(UUID account, Instant at);
}

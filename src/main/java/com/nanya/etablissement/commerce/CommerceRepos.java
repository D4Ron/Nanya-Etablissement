package com.nanya.etablissement.commerce;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class CommerceRepos {
    private CommerceRepos() {
    }

    public interface Offers extends JpaRepository<Offer, UUID> {
        Optional<Offer> findByCode(String code);

        @EntityGraph(attributePaths = "prices")
        List<Offer> findByActiveTrueOrderByName();
    }

    public interface Orders extends JpaRepository<PurchaseOrder, UUID> {
        @EntityGraph(attributePaths = "offer")
        List<PurchaseOrder> findByAccountIdOrderByCreatedAtDesc(UUID accountId);

        @Query("select o.currency, o.offer.code, count(o), sum(o.amount) from PurchaseOrder o where o.status = 'PAID' and o.paidAt >= ?1 group by o.currency, o.offer.code")
        List<Object[]> revenueSince(Instant since);
    }

    public interface Subscriptions extends JpaRepository<Subscription, UUID> {
        @EntityGraph(attributePaths = "offer")
        List<Subscription> findByAccountIdAndEndsAtAfterOrderByEndsAtDesc(UUID accountId, Instant now);

        @EntityGraph(attributePaths = "offer")
        List<Subscription> findByEstablishmentIdAndEndsAtAfter(UUID establishmentId, Instant now);

        List<Subscription> findByEndsAtBeforeAndExpiredAtIsNull(Instant now);

        Optional<Subscription> findFirstByAccountIdAndOfferIdAndEndsAtAfterOrderByEndsAtDesc(UUID accountId, UUID offerId, Instant now);

        Optional<Subscription> findFirstByEstablishmentIdAndOfferIdAndEndsAtAfterOrderByEndsAtDesc(UUID establishmentId, UUID offerId, Instant now);

        long countByEndsAtAfterAndAccountIdIsNotNull(Instant now);
    }
}

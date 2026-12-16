package com.nanya.etablissement.commerce;

import com.nanya.etablissement.commerce.CommerceRepos.*;
import com.nanya.etablissement.core.notify.Inbox;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.payments.OnlinePayment;
import com.nanya.etablissement.core.payments.PaymentPurposeHandler;
import com.nanya.etablissement.learning.LearningAccess;
import com.nanya.etablissement.learning.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Orders become subscriptions once paid; subscriptions open NECE products to learners
 * (LearningAccess.Entitlements) and switch modules on for establishments. Renewing
 * before the end extends from the current end date.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Commerce implements PaymentPurposeHandler, LearningAccess.Entitlements {

    public static final String PURPOSE = "ORDER";

    private final Orders orders;
    private final Subscriptions subscriptions;
    private final EstablishmentRepository establishments;
    private final Inbox inbox;

    @Override
    public String purpose() {
        return PURPOSE;
    }

    @Override
    public void approved(OnlinePayment payment) {
        orders.findById(payment.getPurposeId()).ifPresent(this::fulfil);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean entitled(UUID accountId, Product product) {
        return subscriptions.findByAccountIdAndEndsAtAfterOrderByEndsAtDesc(accountId, Instant.now()).stream()
                .anyMatch(s -> s.activeAt(Instant.now()) && Offer.split(s.getProducts()).contains(product.name()));
    }

    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

    /** Platform orders are not per establishment: date plus a random suffix. */
    String nextNumber() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder("CMD-").append(java.time.LocalDate.now().toString().replace("-", "")).append('-');
        for (int i = 0; i < 6; i++) {
            sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    /** Marks the order paid and opens (or extends) the subscription. Runs once per order. */
    @Transactional
    public Subscription fulfil(PurchaseOrder order) {
        if (order.getStatus() == PurchaseOrder.Status.PAID) {
            return null;
        }
        order.setStatus(PurchaseOrder.Status.PAID);
        order.setPaidAt(Instant.now());
        Offer offer = order.getOffer();
        Instant now = Instant.now();
        boolean forSchool = offer.getAudience() == Offer.Audience.ESTABLISHMENT;
        UUID holder = order.getBeneficiaryAccountId() != null ? order.getBeneficiaryAccountId() : order.getAccountId();
        inbox.send(order.getAccountId(), "PAYMENT", "Commande " + order.getNumber() + " payée",
                offer.getName() + " est actif.", "/commerce/orders/" + order.getId());
        if (!holder.equals(order.getAccountId()) && !forSchoolOffer(offer)) {
            inbox.send(holder, "PAYMENT", "Nouvel abonnement : " + offer.getName(), "Offert par votre parent ou tuteur.", "/learning");
        }
        var current = forSchool
                ? subscriptions.findFirstByEstablishmentIdAndOfferIdAndEndsAtAfterOrderByEndsAtDesc(order.getEstablishmentId(), offer.getId(), now)
                : subscriptions.findFirstByAccountIdAndOfferIdAndEndsAtAfterOrderByEndsAtDesc(holder, offer.getId(), now);
        Duration length = Duration.ofDays(offer.getDurationDays());
        if (current.isPresent()) {
            Subscription s = current.get();
            s.setEndsAt(s.getEndsAt().plus(length));
            return s;
        }
        Subscription s = new Subscription();
        s.setOffer(offer);
        s.setOrderId(order.getId());
        s.setProducts(offer.getProducts());
        s.setModules(offer.getModules());
        s.setStartsAt(now);
        s.setEndsAt(now.plus(length));
        if (forSchool) {
            s.setEstablishmentId(order.getEstablishmentId());
            establishments.findById(order.getEstablishmentId()).ifPresent(e -> {
                Set<ModuleKey> wanted = offer.moduleSet().stream().map(ModuleKey::valueOf).collect(Collectors.toSet());
                e.getModules().addAll(wanted);
                wanted.forEach(m -> e.getModules().addAll(m.requires()));
            });
        } else {
            s.setAccountId(holder);
        }
        return subscriptions.save(s);
    }

    private static boolean forSchoolOffer(Offer offer) {
        return offer.getAudience() == Offer.Audience.ESTABLISHMENT;
    }

    /** Every hour: ends what has run out and switches off modules no longer paid for. */
    @Scheduled(fixedDelayString = "${nanya.subscriptions.check-ms:3600000}", initialDelay = 60000)
    @Transactional
    public void expire() {
        Instant now = Instant.now();
        for (Subscription s : subscriptions.findByEndsAtBeforeAndExpiredAtIsNull(now)) {
            s.setExpiredAt(now);
            if (s.getEstablishmentId() != null && s.getModules() != null) {
                Set<String> stillPaid = subscriptions.findByEstablishmentIdAndEndsAtAfter(s.getEstablishmentId(), now).stream()
                        .flatMap(x -> Offer.split(x.getModules()).stream()).collect(Collectors.toSet());
                establishments.findById(s.getEstablishmentId()).ifPresent(e -> Offer.split(s.getModules()).stream()
                        .filter(m -> !stillPaid.contains(m)).forEach(m -> e.getModules().remove(ModuleKey.valueOf(m))));
                log.info("Subscription {} of establishment {} ended", s.getId(), s.getEstablishmentId());
            }
        }
    }
}

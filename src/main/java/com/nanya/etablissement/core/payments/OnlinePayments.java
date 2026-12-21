package com.nanya.etablissement.core.payments;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Starts online payments, follows them (webhook or polling) and credits their purpose once. */
@Slf4j
@Service
public class OnlinePayments {

    public interface Repo extends JpaRepository<OnlinePayment, UUID> {
        Optional<OnlinePayment> findByProviderAndProviderReference(String provider, String reference);

        List<OnlinePayment> findByStatus(String status);

        Optional<OnlinePayment> findFirstByPurposeAndPurposeIdOrderByCreatedAtDesc(String purpose, UUID purposeId);

        /** Row lock: two webhooks for one payment (providers retry) credit it only once. */
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select p from OnlinePayment p where p.id = :id")
        Optional<OnlinePayment> lockById(@Param("id") UUID id);
    }

    public record Request(UUID establishmentId, String purpose, UUID purposeId, UUID accountId, BigDecimal amount, String currency,
                          String phone, String description, String customerName, String email, String countryCode, String returnUrl) {
    }

    private final Repo payments;
    private final List<PaymentProvider> providers;
    private final Map<String, PaymentPurposeHandler> handlers;

    public OnlinePayments(Repo payments, List<PaymentProvider> providers, List<PaymentPurposeHandler> handlers) {
        this.payments = payments;
        this.providers = providers;
        this.handlers = handlers.stream().collect(Collectors.toMap(PaymentPurposeHandler::purpose, Function.identity()));
    }

    public boolean available(String currency) {
        return providers.stream().anyMatch(p -> p.supports(currency));
    }

    @Transactional
    public PaymentProvider.Started start(Request r) {
        if (r.amount() == null || r.amount().signum() <= 0) {
            throw new BadRequestException("Montant invalide.");
        }
        PaymentProvider provider = providers.stream().filter(p -> p.supports(r.currency())).findFirst()
                .orElseThrow(() -> new BadRequestException("Le paiement en ligne n'est pas encore disponible en " + r.currency() + "."));
        OnlinePayment p = new OnlinePayment();
        p.setEstablishmentId(r.establishmentId());
        p.setPurpose(r.purpose());
        p.setPurposeId(r.purposeId());
        p.setAccountId(r.accountId());
        p.setProvider(provider.name());
        p.setAmount(r.amount());
        p.setCurrency(r.currency());
        p.setPhone(r.phone());
        p = payments.saveAndFlush(p);
        PaymentProvider.Started started = provider.start(new PaymentProvider.Checkout(p, r.description(), r.customerName(), r.email(),
                r.countryCode(), r.returnUrl()));
        p.setProviderReference(started.reference());
        return started;
    }

    /** Asks the provider and credits the purpose if approved. Safe to call many times. */
    @Transactional
    public OnlinePayment refresh(UUID id) {
        OnlinePayment p = payments.lockById(id).orElseThrow(() -> new NotFoundException("Paiement introuvable"));
        if (p.isApplied() || p.getProviderReference() == null) {
            return p;
        }
        PaymentProvider provider = providers.stream().filter(x -> x.name().equals(p.getProvider())).findFirst().orElse(null);
        if (provider == null) {
            return p;
        }
        p.setStatus(provider.status(p));
        if ("approved".equals(p.getStatus())) {
            handlers.get(p.getPurpose()).approved(p);
            p.setApplied(true);
        }
        return p;
    }

    @Transactional
    public boolean webhook(String providerName, String payload, Map<String, String> headers) {
        PaymentProvider provider = providers.stream().filter(x -> x.name().equals(providerName)).findFirst().orElse(null);
        String reference = provider == null ? null : provider.webhookReference(payload, headers);
        if (reference == null) {
            return false;
        }
        payments.findByProviderAndProviderReference(providerName, reference).ifPresent(p -> refresh(p.getId()));
        return true;
    }

    public Optional<OnlinePayment> latestFor(String purpose, UUID purposeId) {
        return payments.findFirstByPurposeAndPurposeIdOrderByCreatedAtDesc(purpose, purposeId);
    }

    /** Polls the provider for the latest payment of something (when the webhook has not come). */
    @Transactional
    public void refreshFor(String purpose, UUID purposeId) {
        latestFor(purpose, purposeId).ifPresent(p -> refresh(p.getId()));
    }

    public Optional<OnlinePayment> find(UUID id) {
        return payments.findById(id);
    }
}

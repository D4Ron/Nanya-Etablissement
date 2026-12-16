package com.nanya.etablissement.commerce;

import com.nanya.etablissement.academics.TeacherScope;
import com.nanya.etablissement.commerce.CommerceRepos.*;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.identity.Role;
import com.nanya.etablissement.core.payments.OnlinePayments;
import com.nanya.etablissement.core.payments.PaymentProvider;
import com.nanya.etablissement.nece.FamilyLinks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Offers (public, per country), orders, payment by Mobile Money, the learner's subscriptions,
 * and the NECE back-office view of offers and revenue.
 */
@Tag(name = "NECE — offres, commandes, abonnements")
@RestController
@RequiredArgsConstructor
@Transactional
public class CommerceController {

    private final Offers offers;
    private final Orders orders;
    private final Subscriptions subscriptions;
    private final Commerce commerce;
    private final OnlinePayments online;
    private final MembershipRepository memberships;
    private final FamilyLinks family;

    public record PriceView(String countryCode, String currency, BigDecimal amount) {
    }

    public record OfferView(UUID id, String code, String name, String description, Offer.Audience audience, Set<String> products,
                            Set<String> modules, int seats, int durationDays, PriceView price, List<PriceView> prices) {
        static OfferView of(Offer o, String country) {
            List<PriceView> all = o.getPrices().stream().map(p -> new PriceView(p.getCountryCode(), p.getCurrency(), p.getAmount())).toList();
            PriceView here = country == null ? null : all.stream().filter(p -> p.countryCode().equals(country)).findFirst().orElse(null);
            return new OfferView(o.getId(), o.getCode(), o.getName(), o.getDescription(), o.getAudience(), o.productSet(), o.moduleSet(),
                    o.getSeats(), o.getDurationDays(), here, all);
        }
    }

    public record OrderRequest(@NotBlank String offerCode, @NotBlank String countryCode, String phone, UUID beneficiaryAccountId,
                               UUID establishmentId, String returnUrl) {
    }

    public record OrderView(UUID id, String number, String offer, PurchaseOrder.Status status, BigDecimal amount, String currency,
                            Instant createdAt, Instant paidAt, String redirectUrl, UUID onlinePaymentId) {
        static OrderView of(PurchaseOrder o, String redirect) {
            return new OrderView(o.getId(), o.getNumber(), o.getOffer().getName(), o.getStatus(), o.getAmount(), o.getCurrency(),
                    o.getCreatedAt(), o.getPaidAt(), redirect, o.getOnlinePaymentId());
        }
    }

    public record SubscriptionView(UUID id, String offer, Set<String> products, Instant startsAt, Instant endsAt, long daysLeft) {
        static SubscriptionView of(Subscription s) {
            return new SubscriptionView(s.getId(), s.getOffer().getName(), Offer.split(s.getProducts()), s.getStartsAt(), s.getEndsAt(),
                    Math.max(0, ChronoUnit.DAYS.between(Instant.now(), s.getEndsAt())));
        }
    }

    public record OfferRequest(@NotBlank String code, @NotBlank String name, String description, @NotNull Offer.Audience audience,
                               String products, String modules, Integer seats, Integer durationDays, Boolean active,
                               List<PriceView> prices) {
    }

    @Operation(summary = "Offres en vente dans un pays (public)")
    @GetMapping("/api/public/offers")
    public List<OfferView> catalogue(@RequestParam(defaultValue = "TG") String country, @RequestParam(required = false) Offer.Audience audience) {
        return offers.findByActiveTrueOrderByName().stream().filter(o -> audience == null || o.getAudience() == audience)
                .filter(o -> o.priceIn(country).isPresent()).map(o -> OfferView.of(o, country)).toList();
    }

    @Operation(summary = "Commander une offre : renvoie la page de paiement Mobile Money (ou active tout de suite si gratuite)")
    @PostMapping("/api/commerce/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderView order(@Valid @RequestBody OrderRequest r) {
        AuthenticatedAccount me = AuthenticatedAccount.require();
        Offer offer = offers.findByCode(r.offerCode()).filter(Offer::isActive).orElseThrow(() -> new NotFoundException("Offre introuvable"));
        OfferPrice price = offer.priceIn(r.countryCode()).orElseThrow(() -> new BadRequestException("Cette offre n'est pas vendue dans ce pays."));
        PurchaseOrder o = new PurchaseOrder();
        o.setNumber(commerce.nextNumber());
        o.setAccountId(me.id());
        o.setOffer(offer);
        o.setCountryCode(r.countryCode());
        o.setCurrency(price.getCurrency());
        o.setAmount(price.getAmount());
        if (offer.getAudience() == Offer.Audience.ESTABLISHMENT) {
            if (r.establishmentId() == null || memberships.findByAccountIdAndEstablishmentIdAndActiveTrue(me.id(), r.establishmentId()).stream()
                    .noneMatch(m -> m.getRole() == Role.DIRECTOR)) {
                throw new ForbiddenException("Seule la direction de l'établissement peut souscrire des modules.");
            }
            o.setEstablishmentId(r.establishmentId());
        } else if (r.beneficiaryAccountId() != null && !r.beneficiaryAccountId().equals(me.id())) {
            if (!family.isParentOf(me.id(), r.beneficiaryAccountId())) {
                throw new ForbiddenException("Vous ne pouvez acheter que pour vous ou pour un enfant rattaché à votre compte.");
            }
            o.setBeneficiaryAccountId(r.beneficiaryAccountId());
        }
        o = orders.save(o);
        if (price.getAmount().signum() == 0) {
            commerce.fulfil(o);
            return OrderView.of(o, null);
        }
        PaymentProvider.Started started = online.start(new OnlinePayments.Request(o.getEstablishmentId(), Commerce.PURPOSE, o.getId(), me.id(),
                o.getAmount(), o.getCurrency(), r.phone(), offer.getName() + " — commande " + o.getNumber(), me.name(), null, r.countryCode(),
                r.returnUrl() == null ? "https://nanya.app/commande" : r.returnUrl()));
        o.setOnlinePaymentId(online.latestFor(Commerce.PURPOSE, o.getId()).map(p -> p.getId()).orElse(null));
        return OrderView.of(o, started.redirectUrl());
    }

    @Operation(summary = "Où en est ma commande (l'accès s'ouvre dès que le paiement est confirmé)")
    @GetMapping("/api/commerce/orders/{id}")
    public OrderView orderStatus(@PathVariable UUID id) {
        PurchaseOrder o = orders.findById(id).filter(x -> x.getAccountId().equals(AuthenticatedAccount.require().id()))
                .orElseThrow(() -> new NotFoundException("Commande introuvable"));
        if (o.getStatus() == PurchaseOrder.Status.PENDING) {
            online.refreshFor(Commerce.PURPOSE, o.getId());
        }
        return OrderView.of(orders.findById(id).orElseThrow(), null);
    }

    @GetMapping("/api/commerce/orders")
    public List<OrderView> myOrders() {
        return orders.findByAccountIdOrderByCreatedAtDesc(AuthenticatedAccount.require().id()).stream().map(o -> OrderView.of(o, null)).toList();
    }

    @GetMapping("/api/commerce/subscriptions")
    public List<SubscriptionView> mySubscriptions() {
        return subscriptions.findByAccountIdAndEndsAtAfterOrderByEndsAtDesc(AuthenticatedAccount.require().id(), Instant.now()).stream()
                .map(SubscriptionView::of).toList();
    }

    // ---- NECE back-office ----

    @PutMapping("/api/admin/offers")
    public OfferView saveOffer(@Valid @RequestBody OfferRequest r) {
        requireBackOffice();
        Offer o = offers.findByCode(r.code()).orElseGet(Offer::new);
        o.setCode(r.code());
        o.setName(r.name());
        o.setDescription(r.description());
        o.setAudience(r.audience());
        o.setProducts(r.products());
        o.setModules(r.modules());
        o.setSeats(r.seats() == null ? 1 : r.seats());
        o.setDurationDays(r.durationDays() == null ? 30 : r.durationDays());
        o.setActive(r.active() == null || r.active());
        if (r.prices() != null) {
            o.getPrices().clear();
            for (PriceView p : r.prices()) {
                OfferPrice price = new OfferPrice();
                price.setOffer(o);
                price.setCountryCode(p.countryCode());
                price.setCurrency(p.currency());
                price.setAmount(p.amount());
                o.getPrices().add(price);
            }
        }
        return OfferView.of(offers.saveAndFlush(o), null);
    }

    @Operation(summary = "Back-office NECE : ventes des 30 derniers jours par offre et devise, abonnés actifs")
    @GetMapping("/api/admin/commerce/summary")
    public Map<String, Object> summary() {
        requireBackOffice();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object[] r : orders.revenueSince(Instant.now().minus(30, ChronoUnit.DAYS))) {
            rows.add(Map.of("currency", r[0], "offer", r[1], "orders", r[2], "amount", r[3]));
        }
        return Map.of("last30Days", rows, "activeLearnerSubscriptions", subscriptions.countByEndsAtAfterAndAccountIdIsNotNull(Instant.now()));
    }

    static void requireBackOffice() {
        if (!TeacherScope.can("ROLE_SUPER_ADMIN") && !TeacherScope.can("ROLE_SUPPORT")) {
            throw new ForbiddenException("Réservé au back-office NECE.");
        }
    }
}

package com.nanya.etablissement.core.payments;

import java.util.Map;

/**
 * One online payment provider: FedaPay for XOF; iHela and Dalapay (Lumicash) for BIF.
 * A provider is a bean only when its keys are set, so an unconfigured one never shows the "Payer" button.
 */
public interface PaymentProvider {

    String WEBHOOK_KEY = "x-nanya-webhook-key";

    record Checkout(OnlinePayment payment, String description, String customerName, String email, String countryCode, String returnUrl) {
    }

    record Started(String reference, String redirectUrl) {
    }

    String name();

    boolean supports(String currencyCode);

    Started start(Checkout checkout);

    /** pending, approved, declined, canceled or failed. */
    String status(String reference);

    /** Same, for providers that need more than the reference to look a payment up. */
    default String status(OnlinePayment payment) {
        return status(payment.getProviderReference());
    }

    /**
     * The transaction reference if the webhook is genuine, else null. Headers are lower-case; the
     * optional key in the webhook path (/api/payments/webhooks/{provider}/{key}) comes as WEBHOOK_KEY.
     */
    String webhookReference(String payload, Map<String, String> headers);
}

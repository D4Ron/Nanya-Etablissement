package com.nanya.etablissement.core.payments;

import java.util.Map;

/** One online payment provider (FedaPay for XOF; Burundian providers to be added). */
public interface PaymentProvider {

    record Checkout(OnlinePayment payment, String description, String customerName, String email, String countryCode, String returnUrl) {
    }

    record Started(String reference, String redirectUrl) {
    }

    String name();

    boolean supports(String currencyCode);

    Started start(Checkout checkout);

    /** pending, approved, declined, canceled or failed. */
    String status(String reference);

    /** The transaction reference if the webhook is genuine, else null. */
    String webhookReference(String payload, Map<String, String> headers);
}

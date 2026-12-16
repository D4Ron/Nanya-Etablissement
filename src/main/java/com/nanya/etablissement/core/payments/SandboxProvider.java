package com.nanya.etablissement.core.payments;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/** Development and tests: every payment is approved. Never on in production. */
@Component
@ConditionalOnProperty(name = "nanya.payments.sandbox", havingValue = "true")
public class SandboxProvider implements PaymentProvider {
    @Override
    public String name() {
        return "sandbox";
    }

    @Override
    public boolean supports(String currencyCode) {
        return true;
    }

    @Override
    public Started start(Checkout checkout) {
        String ref = "sbx-" + UUID.randomUUID();
        return new Started(ref, checkout.returnUrl() + (checkout.returnUrl().contains("?") ? "&" : "?") + "sandbox=" + ref);
    }

    @Override
    public String status(String reference) {
        return "approved";
    }

    @Override
    public String webhookReference(String payload, Map<String, String> headers) {
        return null;
    }
}

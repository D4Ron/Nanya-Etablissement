package com.nanya.etablissement.core.payments;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.TreeMap;

/** Provider callbacks. The signature is checked by the provider class; the status is always re-read from the provider. */
@RestController
@RequestMapping("/api/payments/webhooks")
@RequiredArgsConstructor
public class PaymentWebhookController {

    private final OnlinePayments payments;

    @PostMapping({"/{provider}", "/{provider}/{key}"})
    public ResponseEntity<Void> receive(@PathVariable String provider, @PathVariable(required = false) String key,
                                        @RequestBody(required = false) String payload, @RequestHeader Map<String, String> headers) {
        Map<String, String> lower = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        lower.putAll(headers);
        lower.remove(PaymentProvider.WEBHOOK_KEY);
        if (key != null) {
            lower.put(PaymentProvider.WEBHOOK_KEY, key);
        }
        payload = payload == null ? "" : payload;
        return payments.webhook(provider, payload, lower) ? ResponseEntity.ok().build() : ResponseEntity.badRequest().build();
    }
}

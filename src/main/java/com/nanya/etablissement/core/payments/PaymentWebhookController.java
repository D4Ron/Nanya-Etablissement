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

    @PostMapping("/{provider}")
    public ResponseEntity<Void> receive(@PathVariable String provider, @RequestBody String payload, @RequestHeader Map<String, String> headers) {
        Map<String, String> lower = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        lower.putAll(headers);
        return payments.webhook(provider, payload, lower) ? ResponseEntity.ok().build() : ResponseEntity.badRequest().build();
    }
}

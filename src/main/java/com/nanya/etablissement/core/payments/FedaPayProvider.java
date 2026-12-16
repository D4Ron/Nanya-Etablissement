package com.nanya.etablissement.core.payments;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FedaPay (Mobile Money in XOF countries). Keys come from FEDAPAY_SECRET_KEY and
 * FEDAPAY_WEBHOOK_SECRET; FEDAPAY_ENVIRONMENT=live switches from the sandbox.
 */
@Component
@ConditionalOnExpression("'${nanya.fedapay.secret-key:}' != ''")
public class FedaPayProvider implements PaymentProvider {

    private final RestClient api;
    private final String webhookSecret;
    private final ObjectMapper json;

    public FedaPayProvider(@Value("${nanya.fedapay.secret-key}") String secret, @Value("${nanya.fedapay.webhook-secret:}") String webhookSecret,
                           @Value("${nanya.fedapay.environment:sandbox}") String environment, ObjectMapper json) {
        String base = "live".equals(environment) ? "https://api.fedapay.com/v1/" : "https://sandbox-api.fedapay.com/v1/";
        this.api = RestClient.builder().baseUrl(base).defaultHeader("Authorization", "Bearer " + secret).build();
        this.webhookSecret = webhookSecret;
        this.json = json;
    }

    @Override
    public String name() {
        return "fedapay";
    }

    @Override
    public boolean supports(String currencyCode) {
        return "XOF".equals(currencyCode);
    }

    @Override
    public Started start(Checkout c) {
        String[] names = (c.customerName() == null ? "Client Nanya" : c.customerName()).split(" ", 2);
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("firstname", names[0]);
        customer.put("lastname", names.length > 1 ? names[1] : names[0]);
        if (c.email() != null) {
            customer.put("email", c.email());
        }
        if (c.payment().getPhone() != null) {
            customer.put("phone_number", Map.of("number", c.payment().getPhone(), "country", c.countryCode().toLowerCase()));
        }
        JsonNode created = transaction(api.post().uri("transactions").contentType(MediaType.APPLICATION_JSON).body(Map.of(
                "description", c.description(), "amount", c.payment().getAmount().longValue(),
                "currency", Map.of("iso", c.payment().getCurrency()), "callback_url", c.returnUrl(), "customer", customer,
                "custom_metadata", Map.of("online_payment_id", c.payment().getId().toString()))).retrieve().body(String.class));
        String id = created.get("id").asString();
        JsonNode token = json.readTree(api.post().uri("transactions/{id}/token", id).retrieve().body(String.class));
        return new Started(id, token.get("url").asString());
    }

    @Override
    public String status(String reference) {
        String status = transaction(api.get().uri("transactions/{id}", reference).retrieve().body(String.class)).path("status").asString("pending");
        return switch (status) {
            case "approved", "transferred" -> "approved";
            case "declined" -> "declined";
            case "canceled", "refunded" -> "canceled";
            case "pending" -> "pending";
            default -> "failed";
        };
    }

    @Override
    public String webhookReference(String payload, Map<String, String> headers) {
        String header = headers.get("x-fedapay-signature");
        if (webhookSecret.isBlank() || header == null) {
            return null;
        }
        Map<String, String> parts = new LinkedHashMap<>();
        for (String part : header.split(",")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2) {
                parts.put(kv[0].trim(), kv[1].trim());
            }
        }
        String time = parts.get("t");
        String signature = parts.get("s");
        if (time == null || signature == null || Math.abs(System.currentTimeMillis() / 1000 - Long.parseLong(time)) > 600) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(mac.doFinal((time + "." + payload).getBytes(StandardCharsets.UTF_8)));
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8))) {
                return null;
            }
        } catch (Exception e) {
            return null;
        }
        JsonNode id = json.readTree(payload).path("entity").path("id");
        return id.isMissingNode() || id.isNull() ? null : id.asString();
    }

    private JsonNode transaction(String body) {
        JsonNode root = json.readTree(body);
        JsonNode t = root.has("v1/transaction") ? root.get("v1/transaction") : root.has("transaction") ? root.get("transaction") : root;
        if (!t.has("id")) {
            throw new IllegalStateException("Réponse FedaPay inattendue.");
        }
        return t;
    }
}

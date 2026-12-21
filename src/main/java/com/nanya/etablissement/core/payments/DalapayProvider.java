package com.nanya.etablissement.core.payments;

import com.nanya.etablissement.core.common.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.RoundingMode;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dalapay (aggregator): Lumicash in Burundi, in BIF. The parent gets an SMS / USSD request
 * on the phone and approves it with the Lumicash PIN; there is no payment page.
 * <p>
 * Written from the public API reference at https://docs.dalapay.tech (payment_c2b, status,
 * HMAC-SHA512 signature over the request and the callback). NOT TESTED against Dalapay: the
 * keys come with a merchant contract. Off unless NANYA_DALAPAY_SECRET_KEY, NANYA_DALAPAY_MERCHANT_ID
 * and NANYA_DALAPAY_PUBLIC_ID are set.
 */
@Component
@Order(20)
@ConditionalOnExpression("'${nanya.dalapay.secret-key:}' != '' and '${nanya.dalapay.merchant-id:}' != '' and '${nanya.dalapay.public-id:}' != ''")
public class DalapayProvider implements PaymentProvider {

    private final RestClient api;
    private final String secret;
    private final String merchantId;
    private final String publicId;
    private final int providerId;
    private final String callbackUrl;
    private final ObjectMapper json;

    public DalapayProvider(@Value("${nanya.dalapay.secret-key}") String secret, @Value("${nanya.dalapay.merchant-id}") String merchantId,
                           @Value("${nanya.dalapay.public-id}") String publicId,
                           @Value("${nanya.dalapay.base-url:https://api.dalapay.tech}") String baseUrl,
                           @Value("${nanya.dalapay.provider-id:2195}") int providerId,
                           @Value("${nanya.dalapay.callback-url:https://${APP_DOMAIN:localhost}/api/payments/webhooks/dalapay}") String callbackUrl,
                           ObjectMapper json) {
        this.api = RestClient.builder().baseUrl(baseUrl).build();
        this.secret = secret;
        this.merchantId = merchantId;
        this.publicId = publicId;
        this.providerId = providerId;
        this.callbackUrl = callbackUrl;
        this.json = json;
    }

    @Override
    public String name() {
        return "dalapay";
    }

    @Override
    public boolean supports(String currencyCode) {
        return "BIF".equals(currencyCode);
    }

    @Override
    public Started start(Checkout c) {
        String phone = burundiPhone(c.payment().getPhone());
        String orderId = c.payment().getId().toString();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("merchant_id", merchantId);
        body.put("customer_id", phone);
        body.put("customer_user_id", c.payment().getAccountId() == null ? orderId : c.payment().getAccountId().toString());
        body.put("order_id", orderId);
        body.put("amount", c.payment().getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
        body.put("currency", "BIF");
        body.put("country", "BI");
        body.put("callback_url", callbackUrl);
        body.put("provider_id", providerId);
        JsonNode answer = call("payment_c2b", body);
        int status = answer.path("status").asInt(-1);
        if (answer.path("result").path("code").asInt(0) != 0 || status == 3 || status == 4) {
            String message = answer.path("result").path("message").asString("");
            throw new BadRequestException("Lumicash a refusé le paiement" + (message.isBlank() ? "." : " : " + message));
        }
        String redirect = answer.path("extra").path("customer_redirect").asString("");
        return new Started(orderId, redirect.isBlank() ? c.returnUrl() : redirect);
    }

    @Override
    public String status(String reference) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("merchant_id", merchantId);
        body.put("order_id", reference);
        return switch (call("status", body).path("status").asInt(-1)) {
            case 2 -> "approved";
            case 3 -> "failed";
            case 4, 5 -> "canceled";
            case 0, 1, 6 -> "pending";
            default -> "failed";
        };
    }

    @Override
    public String webhookReference(String payload, Map<String, String> headers) {
        JsonNode body;
        try {
            body = payload.trim().startsWith("{") ? json.readTree(payload) : form(payload);
        } catch (Exception e) {
            return null;
        }
        String signature = body.path("signature").asString("");
        if (signature.isBlank() || !merchantId.equals(body.path("merchant_id").asString(merchantId))) {
            return null;
        }
        // The documented PHP example drops nested objects (a typo in its recursion); accept either reading.
        if (!same(sign(body, true), signature) && !same(sign(body, false), signature)) {
            return null;
        }
        String orderId = body.path("order_id").asString("");
        return orderId.isBlank() ? null : orderId;
    }

    private JsonNode call(String method, Map<String, Object> body) {
        body.put("signature", sign(json.valueToTree(body), true));
        try {
            return json.readTree(api.post().uri("/{publicId}/{method}", publicId, method).contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON).body(body).retrieve().body(String.class));
        } catch (RestClientResponseException e) {
            throw new BadRequestException("Lumicash (Dalapay) ne répond pas : " + e.getStatusCode().value() + ".");
        }
    }

    /** Dalapay's signature: key + value of every field in order (nested as parent.child), HMAC-SHA512, lower-case hex. */
    String sign(JsonNode body, boolean nested) {
        StringBuilder text = new StringBuilder();
        flatten(body, "", nested, text);
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(text.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void flatten(JsonNode node, String prefix, boolean nested, StringBuilder out) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> e : node.properties()) {
                field(e.getKey(), e.getValue(), prefix, nested, out);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                field(String.valueOf(i), node.get(i), prefix, nested, out);
            }
        }
    }

    private static void field(String key, JsonNode value, String prefix, boolean nested, StringBuilder out) {
        if (value.isContainer()) {
            if (nested) {
                flatten(value, prefix + key + ".", true, out);
            }
        } else if (!"signature".equals(key)) {
            // PHP string conversion: true is "1", false and null are "".
            out.append(prefix).append(key).append(value.isBoolean() ? (value.asBoolean() ? "1" : "") : value.isNull() ? "" : value.asString());
        }
    }

    private ObjectNode form(String payload) {
        ObjectNode node = json.createObjectNode();
        for (String pair : payload.split("&")) {
            String[] kv = pair.split("=", 2);
            if (!kv[0].isBlank()) {
                node.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
            }
        }
        return node;
    }

    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    /** 257 followed by the 8-digit number, as Dalapay expects (e.g. 25761234567). */
    static String burundiPhone(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (digits.startsWith("00")) {
            digits = digits.substring(2);
        }
        if (digits.length() == 8) {
            digits = "257" + digits;
        }
        if (!digits.matches("257\\d{8}")) {
            throw new BadRequestException("Numéro Lumicash invalide : 8 chiffres, avec ou sans +257.");
        }
        return digits;
    }
}

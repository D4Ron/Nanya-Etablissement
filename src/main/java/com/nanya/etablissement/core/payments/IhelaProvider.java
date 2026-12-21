package com.nanya.etablissement.core.payments;

import com.nanya.etablissement.core.common.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * iHela (Burundian payment gateway, banks and wallets) in BIF: a bill is created in the parent's
 * iHela account (phone number, e-mail or iHela ID); the parent pays it in the iHela app or on the
 * confirmation page, from iHela or a partner bank.
 * <p>
 * Written from iHela's merchant client (github.com/ubuviz/ihela-php-client, by iHela's publisher)
 * and bankingdocs.ihela.bi: OAuth2 client credentials, bill/init, bill/verify. NOT TESTED against
 * iHela: credentials and production access (VPN) come with a merchant agreement. The callback
 * format is not public, so a callback is only a hint: it must carry the secret key in its URL
 * (/api/payments/webhooks/ihela/{NANYA_IHELA_WEBHOOK_KEY}) and the status is always re-read from
 * bill/verify. Off unless NANYA_IHELA_CLIENT_ID and NANYA_IHELA_CLIENT_SECRET are set.
 */
@Component
@Order(10)
@ConditionalOnExpression("'${nanya.ihela.client-id:}' != '' and '${nanya.ihela.client-secret:}' != ''")
public class IhelaProvider implements PaymentProvider {

    private final RestClient api;
    private final RestClient oauth;
    private final String clientId;
    private final String clientSecret;
    private final String webhookKey;
    private final ObjectMapper json;
    private String token;
    private Instant tokenUntil = Instant.EPOCH;

    public IhelaProvider(@Value("${nanya.ihela.client-id}") String clientId, @Value("${nanya.ihela.client-secret}") String clientSecret,
                         @Value("${nanya.ihela.environment:test}") String environment,
                         @Value("${nanya.ihela.api-url:}") String apiUrl, @Value("${nanya.ihela.oauth-url:}") String oauthUrl,
                         @Value("${nanya.ihela.webhook-key:}") String webhookKey, ObjectMapper json) {
        boolean live = "live".equals(environment);
        this.api = RestClient.builder().baseUrl(!apiUrl.isBlank() ? apiUrl : live ? "https://api.ihela.bi" : "http://testproxy.ihela.bi:8080").build();
        this.oauth = RestClient.builder().baseUrl(!oauthUrl.isBlank() ? oauthUrl : live ? "https://oa2.ihela.bi" : "http://testproxy.ihela.bi:8080/oAuth2").build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.webhookKey = webhookKey;
        this.json = json;
    }

    @Override
    public String name() {
        return "ihela";
    }

    @Override
    public boolean supports(String currencyCode) {
        return "BIF".equals(currencyCode);
    }

    @Override
    public Started start(Checkout c) {
        String user = c.payment().getPhone() != null && !c.payment().getPhone().isBlank() ? c.payment().getPhone().replaceAll("[\\s.-]", "") : c.email();
        if (user == null || user.isBlank()) {
            throw new BadRequestException("Indiquez le numéro de téléphone (ou l'e-mail) de votre compte iHela.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", c.payment().getAmount().longValue());
        body.put("merchant_reference", c.payment().getId().toString());
        body.put("description", c.description());
        body.put("user", user);
        body.put("redirect_uri", c.returnUrl());
        JsonNode answer = post("/api/v2/payments/bill/init/", body);
        JsonNode bill = answer.has("bill") ? answer.get("bill") : answer;
        String code = bill.path("code").asString("");
        if (code.isBlank()) {
            throw new BadRequestException("iHela n'a pas créé la facture" + message(answer));
        }
        String confirm = bill.path("confirmation_uri").asString("");
        return new Started(code, confirm.isBlank() ? c.returnUrl() : confirm);
    }

    @Override
    public String status(String reference) {
        return verify(reference, null);
    }

    @Override
    public String status(OnlinePayment payment) {
        return verify(payment.getProviderReference(), payment.getId().toString());
    }

    private String verify(String billCode, String merchantReference) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reference", billCode);
        if (merchantReference != null) {
            body.put("code", merchantReference);
        }
        JsonNode answer = post("/api/v2/payments/bill/verify/", body);
        JsonNode bill = answer.has("bill") ? answer.get("bill") : answer;
        return switch (bill.path("status").asString("").trim().toLowerCase()) {
            case "paid" -> "approved";
            case "pending", "" -> "pending";
            case "expired", "cancelled", "canceled" -> "canceled";
            default -> "failed";
        };
    }

    @Override
    public String webhookReference(String payload, Map<String, String> headers) {
        String key = headers.get(WEBHOOK_KEY);
        if (webhookKey.isBlank() || key == null
                || !MessageDigest.isEqual(webhookKey.getBytes(StandardCharsets.UTF_8), key.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        Map<String, String> fields = new LinkedHashMap<>();
        try {
            if (payload.trim().startsWith("{")) {
                JsonNode body = json.readTree(payload);
                JsonNode bill = body.has("bill") ? body.get("bill") : body;
                for (String name : new String[]{"code", "reference", "bill_code"}) {
                    fields.put(name, bill.path(name).asString(""));
                }
            } else {
                for (String pair : payload.split("&")) {
                    String[] kv = pair.split("=", 2);
                    fields.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
                }
            }
        } catch (Exception e) {
            return null;
        }
        // The bill code looks like BILL-20200101-N7EKDYOU6R; which field carries it is not documented.
        return fields.values().stream().filter(v -> v != null && v.toUpperCase().startsWith("BILL")).findFirst()
                .orElse(null);
    }

    private JsonNode post(String path, Map<String, Object> body) {
        try {
            return json.readTree(api.post().uri(path).header("Authorization", "Bearer " + token()).contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON).body(body).retrieve().body(String.class));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 401) {
                tokenUntil = Instant.EPOCH;
            }
            throw new BadRequestException("iHela ne répond pas : " + e.getStatusCode().value() + ".");
        }
    }

    private synchronized String token() {
        if (token == null || Instant.now().isAfter(tokenUntil)) {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            JsonNode answer = json.readTree(oauth.post().uri("/token/").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON).body(form).retrieve().body(String.class));
            token = answer.path("access_token").asString("");
            if (token.isBlank()) {
                throw new IllegalStateException("Jeton iHela refusé.");
            }
            tokenUntil = Instant.now().plusSeconds(Math.max(60, answer.path("expires_in").asLong(3600) - 60));
        }
        return token;
    }

    private static String message(JsonNode answer) {
        String m = answer.path("message").asString(answer.path("detail").asString(""));
        return m.isBlank() ? "." : " : " + m + ".";
    }
}

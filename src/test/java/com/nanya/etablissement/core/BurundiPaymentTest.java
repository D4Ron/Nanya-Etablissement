package com.nanya.etablissement.core;

import com.jayway.jsonpath.JsonPath;
import com.nanya.etablissement.core.payments.OnlinePayment;
import com.nanya.etablissement.core.payments.OnlinePayments;
import com.nanya.etablissement.core.payments.PaymentProvider;
import com.nanya.etablissement.core.payments.PaymentPurposeHandler;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Online payment in Burundi (BIF) with iHela and Dalapay, their HTTP APIs replaced by a local
 * fake server. No sandbox provider here: only what is configured may be offered.
 */
@TestPropertySource(properties = {
        "nanya.payments.sandbox=false",
        "nanya.dalapay.public-id=pub-test",
        "nanya.dalapay.merchant-id=merchant-test",
        "nanya.dalapay.secret-key=dalapay-test-secret",
        "nanya.dalapay.provider-id=14",
        "nanya.ihela.client-id=ihela-test-client",
        "nanya.ihela.client-secret=ihela-test-secret",
        "nanya.ihela.webhook-key=ihela-test-webhook-key"
})
class BurundiPaymentTest extends ApiTest {

    static final String DALAPAY_SECRET = "dalapay-test-secret";
    static final HttpServer FAKE;
    static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    static final AtomicInteger DALAPAY_STATUS = new AtomicInteger(1);
    static final AtomicReference<String> IHELA_STATUS = new AtomicReference<>("Pending");
    static final AtomicInteger IHELA_BILLS = new AtomicInteger();

    static {
        try {
            FAKE = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        FAKE.createContext("/", BurundiPaymentTest::fake);
        FAKE.start();
    }

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) {
        String base = "http://127.0.0.1:" + FAKE.getAddress().getPort();
        registry.add("nanya.dalapay.base-url", () -> base + "/dalapay");
        registry.add("nanya.ihela.api-url", () -> base + "/ihela");
        registry.add("nanya.ihela.oauth-url", () -> base + "/ihela/oAuth2");
    }

    @AfterAll
    static void stop() {
        FAKE.stop(0);
    }

    /** Stands for an invoice: counts how many times each payment is credited. */
    @TestConfiguration
    static class Counting {
        static final Map<UUID, AtomicInteger> CREDITED = new java.util.concurrent.ConcurrentHashMap<>();

        @Bean
        PaymentPurposeHandler countingPurpose() {
            return new PaymentPurposeHandler() {
                @Override
                public String purpose() {
                    return "test";
                }

                @Override
                public void approved(OnlinePayment payment) {
                    CREDITED.computeIfAbsent(payment.getId(), k -> new AtomicInteger()).incrementAndGet();
                }
            };
        }
    }

    @Autowired
    OnlinePayments online;
    @Autowired
    List<PaymentProvider> providers;

    @BeforeEach
    void reset() {
        REQUESTS.clear();
        DALAPAY_STATUS.set(1);
        IHELA_STATUS.set("Pending");
    }

    @Test
    void onlyConfiguredProvidersAreOffered() throws Exception {
        assertThat(providers).extracting(PaymentProvider::name).containsExactly("ihela", "dalapay");
        assertThat(online.available("BIF")).isTrue();
        assertThat(online.available("XOF")).isFalse();
        // Togo (XOF) has no provider in this configuration: no "Payer" button for the family.
        String parent = login("parent@nanya.test");
        String kid = read(get("/api/portal/children", parent, "tokoin"), "$[0].id");
        get("/api/portal/children/" + kid + "/invoices", parent, "tokoin").andExpect(jsonPath("$[0].onlinePayment").value(false));
    }

    @Test
    void dalapayLumicashPaymentIsCreditedOnceDespiteRepeatedCallbacks() throws Exception {
        PaymentProvider dalapay = providers.stream().filter(p -> p.name().equals("dalapay")).findFirst().orElseThrow();
        PaymentProvider.Started started = dalapay.start(checkout(payment("dalapay", "+257 61 23 45 67")));
        UUID id = UUID.fromString(started.reference());
        String sent = REQUESTS.stream().filter(r -> r.startsWith("POST /dalapay/pub-test/payment_c2b")).findFirst().orElseThrow();
        String body = sent.substring(sent.indexOf('{'));
        assertThat((String) JsonPath.read(body, "$.customer_id")).isEqualTo("25761234567");
        assertThat((String) JsonPath.read(body, "$.currency")).isEqualTo("BIF");
        assertThat((String) JsonPath.read(body, "$.signature")).isEqualTo(sign(
                "merchant_idmerchant-testcustomer_id25761234567customer_user_id" + JsonPath.read(body, "$.customer_user_id")
                        + "order_id" + id + "amount15000.00currencyBIFcountryBIcallback_url" + JsonPath.read(body, "$.callback_url")
                        + "provider_id14"));

        // Callback before the money arrived: nothing credited.
        String pending = callback(id, 1);
        webhook("dalapay", pending).andExpect(status().isOk());
        assertThat(credited(id)).isZero();

        DALAPAY_STATUS.set(2);
        String done = callback(id, 2);
        webhook("dalapay", done).andExpect(status().isOk());
        webhook("dalapay", done).andExpect(status().isOk());
        assertThat(credited(id)).isEqualTo(1);
        assertThat(online.find(id).orElseThrow().getStatus()).isEqualTo("approved");
        assertThat(online.refresh(id).isApplied()).isTrue();
        assertThat(credited(id)).isEqualTo(1);
    }

    @Test
    void dalapayCallbackWithABadSignatureIsRefused() throws Exception {
        PaymentProvider dalapay = providers.stream().filter(p -> p.name().equals("dalapay")).findFirst().orElseThrow();
        UUID id = UUID.fromString(dalapay.start(checkout(payment("dalapay", "61234567"))).reference());
        DALAPAY_STATUS.set(2);
        String forged = callback(id, 2).replaceAll("\"signature\":\"[0-9a-f]+\"", "\"signature\":\"" + "0".repeat(128) + "\"");
        webhook("dalapay", forged).andExpect(status().isBadRequest());
        webhook("dalapay", "{\"order_id\":\"" + id + "\",\"status\":2}").andExpect(status().isBadRequest());
        assertThat(credited(id)).isZero();
        assertThat(REQUESTS).noneMatch(r -> r.startsWith("POST /dalapay/pub-test/status"));
    }

    @Test
    void dalapayRefusesANumberThatIsNotBurundian() throws Exception {
        PaymentProvider dalapay = providers.stream().filter(p -> p.name().equals("dalapay")).findFirst().orElseThrow();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dalapay.start(checkout(payment("dalapay", "+22891234567"))))
                .hasMessageContaining("Lumicash");
    }

    @Test
    void ihelaBillIsPaidThenCreditedOnceAndNeedsTheWebhookKey() throws Exception {
        // OnlinePayments picks iHela first for BIF.
        UUID purposeId = UUID.randomUUID();
        PaymentProvider.Started started = online.start(new OnlinePayments.Request(null, "test", purposeId, null, new BigDecimal("15000"), "BIF",
                "+257 79 00 00 01", "Scolarité test", "Parent Test", null, "BI", "https://ecole.example.bi/#/f-paiements"));
        assertThat(started.reference()).startsWith("BILL-");
        assertThat(started.redirectUrl()).contains("/confirm/");
        OnlinePayment payment = online.latestFor("test", purposeId).orElseThrow();
        assertThat(payment.getProvider()).isEqualTo("ihela");
        String init = REQUESTS.stream().filter(r -> r.startsWith("POST /ihela/api/v2/payments/bill/init/")).findFirst().orElseThrow();
        assertThat(init).contains("Authorization: Bearer ihela-token").contains("\"user\":\"+25779000001\"")
                .contains("\"merchant_reference\":\"" + payment.getId() + "\"");

        IHELA_STATUS.set("Paid");
        String callback = "{\"code\":\"" + payment.getId() + "\",\"reference\":\"" + started.reference() + "\",\"status\":\"Paid\"}";
        webhook("ihela", callback).andExpect(status().isBadRequest());
        webhook("ihela/wrong-key", callback).andExpect(status().isBadRequest());
        assertThat(credited(payment.getId())).isZero();

        webhook("ihela/ihela-test-webhook-key", callback).andExpect(status().isOk());
        webhook("ihela/ihela-test-webhook-key", callback).andExpect(status().isOk());
        assertThat(credited(payment.getId())).isEqualTo(1);
        assertThat(online.find(payment.getId()).orElseThrow().isApplied()).isTrue();
        assertThat(REQUESTS).anyMatch(r -> r.startsWith("POST /ihela/api/v2/payments/bill/verify/") && r.contains(started.reference()));
    }

    // ---- helpers ----

    private OnlinePayment payment(String provider, String phone) {
        OnlinePayment p = new OnlinePayment();
        p.setId(UUID.randomUUID());
        p.setPurpose("test");
        p.setPurposeId(UUID.randomUUID());
        p.setProvider(provider);
        p.setAmount(new BigDecimal("15000"));
        p.setCurrency("BIF");
        p.setPhone(phone);
        return p;
    }

    /** Saves the payment as OnlinePayments.start would, so the webhook finds it. */
    private PaymentProvider.Checkout checkout(OnlinePayment p) {
        jdbc.update("insert into online_payments (id, purpose, purpose_id, provider, provider_reference, amount, currency, phone, status, applied, created_at, updated_at) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?, 'pending', false, current_timestamp, current_timestamp)",
                p.getId(), p.getPurpose(), p.getPurposeId(), p.getProvider(), p.getId().toString(), p.getAmount(), p.getCurrency(), p.getPhone());
        return new PaymentProvider.Checkout(p, "Scolarité test", "Parent Test", null, "BI", "https://ecole.example.bi/#/f-paiements");
    }

    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    private static int credited(UUID id) {
        AtomicInteger n = Counting.CREDITED.get(id);
        return n == null ? 0 : n.get();
    }

    private org.springframework.test.web.servlet.ResultActions webhook(String path, String json) throws Exception {
        return mvc.perform(post("/api/payments/webhooks/" + path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** A Dalapay callback, signed as their documentation says (nested fields as parent.child). */
    private static String callback(UUID id, int status) {
        String text = "merchant_idmerchant-testorder_id" + id + "transaction_id732007046722transaction_refMP.1status" + status
                + "result.code0result.messageOK";
        return "{\"merchant_id\":\"merchant-test\",\"order_id\":\"" + id + "\",\"transaction_id\":\"732007046722\",\"transaction_ref\":\"MP.1\","
                + "\"status\":" + status + ",\"result\":{\"code\":0,\"message\":\"OK\"},\"signature\":\"" + sign(text) + "\"}";
    }

    private static String sign(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(DALAPAY_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** The fake Dalapay and iHela APIs. */
    private static void fake(HttpExchange x) throws IOException {
        String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String path = x.getRequestURI().getPath();
        REQUESTS.add(x.getRequestMethod() + " " + path + "\nAuthorization: " + x.getRequestHeaders().getFirst("Authorization") + "\n" + body);
        String answer;
        int code = 200;
        if (path.equals("/dalapay/pub-test/payment_c2b")) {
            String order = JsonPath.read(body, "$.order_id");
            answer = "{\"order_id\":\"" + order + "\",\"transaction_id\":\"732007046722\",\"status\":1,\"result\":{\"code\":0,\"message\":\"OK\"}}";
        } else if (path.equals("/dalapay/pub-test/status")) {
            String order = JsonPath.read(body, "$.order_id");
            answer = "{\"order_id\":\"" + order + "\",\"status\":" + DALAPAY_STATUS.get() + ",\"result\":{\"code\":0,\"message\":\"OK\"}}";
        } else if (path.equals("/ihela/oAuth2/token/")) {
            answer = body.contains("grant_type=client_credentials") && body.contains("client_id=ihela-test-client")
                    ? "{\"access_token\":\"ihela-token\",\"token_type\":\"Bearer\",\"expires_in\":36000}" : null;
            code = answer == null ? 401 : 200;
        } else if (path.equals("/ihela/api/v2/payments/bill/init/")) {
            String bill = "BILL-20261221-TEST" + IHELA_BILLS.incrementAndGet();
            answer = "{\"bill\":{\"code\":\"" + bill + "\",\"amount\":\"15000.00\",\"currency_info\":{\"iso_alpha_code\":\"BIF\"},"
                    + "\"confirmation_uri\":\"https://testgate.ihela.online/banking/bill/" + bill + "/confirm/\",\"payment_reference\":null}}";
        } else if (path.equals("/ihela/api/v2/payments/bill/verify/")) {
            answer = "{\"reference\":\"" + JsonPath.read(body, "$.reference") + "\",\"status\":\"" + IHELA_STATUS.get() + "\",\"message\":\"\"}";
        } else {
            answer = null;
            code = 404;
        }
        byte[] bytes = (answer == null ? "{}" : answer).getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("Content-Type", "application/json");
        x.sendResponseHeaders(code, bytes.length);
        try (OutputStream out = x.getResponseBody()) {
            out.write(bytes);
        }
    }
}

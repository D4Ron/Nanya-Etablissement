package com.nanya.etablissement.core.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

/**
 * The providers. Each channel is an HTTP gateway configured by environment variables
 * (NANYA_SMS_URL / NANYA_SMS_TOKEN / NANYA_SMS_SENDER, NANYA_WHATSAPP_URL...). Without a URL the
 * message is only written to the log, which is what development and tests use.
 * Any provider that accepts {"to","message","sender"} with a bearer token fits; others get
 * their own Gateway class.
 */
@Slf4j
@Configuration
public class Gateways {

    @Bean
    Gateway smsGateway(@Value("${nanya.sms.url:}") String url, @Value("${nanya.sms.token:}") String token,
                       @Value("${nanya.sms.sender:NANYA}") String sender) {
        return http(Channel.SMS, url, token, sender);
    }

    @Bean
    Gateway whatsappGateway(@Value("${nanya.whatsapp.url:}") String url, @Value("${nanya.whatsapp.token:}") String token) {
        return http(Channel.WHATSAPP, url, token, "NANYA");
    }

    private Gateway http(Channel channel, String url, String token, String sender) {
        RestClient client = url.isBlank() ? null : RestClient.builder().baseUrl(url)
                .defaultHeader("Authorization", "Bearer " + token).build();
        return new Gateway() {
            @Override
            public Channel channel() {
                return channel;
            }

            @Override
            public String send(String to, String body) {
                if (client == null) {
                    log.info("[{} non envoyé, pas de fournisseur configuré] {} : {}", channel, to, body);
                    return "log-" + UUID.randomUUID();
                }
                Map<?, ?> response = client.post().contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("to", to, "message", body, "sender", sender))
                        .retrieve().body(Map.class);
                Object id = response == null ? null : response.get("id");
                return id == null ? "ok" : id.toString();
            }
        };
    }
}

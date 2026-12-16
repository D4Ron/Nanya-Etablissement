package com.nanya.etablissement.core.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Sends queued messages every 15 seconds; a failed message is retried up to 5 times. */
@Slf4j
@Component
public class MessageSender {

    private final Notifier.Messages messages;
    private final Map<Channel, Gateway> gateways;

    public MessageSender(Notifier.Messages messages, List<Gateway> gateways) {
        this.messages = messages;
        this.gateways = gateways.stream().collect(Collectors.toMap(Gateway::channel, Function.identity()));
    }

    @Scheduled(fixedDelayString = "${nanya.messages.delay-ms:15000}")
    @Transactional
    public int sendQueued() {
        List<OutboundMessage> batch = messages.findTop50ByStatusAndAttemptsLessThanOrderByCreatedAt("queued", 5);
        for (OutboundMessage m : batch) {
            m.setAttempts(m.getAttempts() + 1);
            try {
                Gateway gateway = gateways.get(m.getChannel());
                m.setProviderId(gateway.send(m.getTo(), m.getBody()));
                m.setStatus("sent");
                m.setSentAt(Instant.now());
                m.setError(null);
            } catch (Exception e) {
                m.setError(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().substring(0, Math.min(250, e.getMessage().length())));
                if (m.getAttempts() >= 5) {
                    m.setStatus("failed");
                }
                log.warn("Message {} non envoyé : {}", m.getId(), m.getError());
            }
        }
        return batch.size();
    }
}

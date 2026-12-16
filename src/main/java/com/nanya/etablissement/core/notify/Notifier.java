package com.nanya.etablissement.core.notify;

import com.nanya.etablissement.core.common.Phone;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Queues messages; MessageSender sends them. Queuing is part of the caller's transaction. */
@Service
@RequiredArgsConstructor
public class Notifier {

    public interface Messages extends JpaRepository<OutboundMessage, UUID> {
        List<OutboundMessage> findTop50ByStatusAndAttemptsLessThanOrderByCreatedAt(String status, int attempts);

        List<OutboundMessage> findTop100ByEstablishmentIdOrderByCreatedAtDesc(UUID establishmentId);

        List<OutboundMessage> findByToOrderByCreatedAtDesc(String to);
    }

    private final Messages messages;

    @Transactional
    public OutboundMessage queue(UUID establishmentId, Channel channel, String phone, String body, String kind) {
        if (phone == null || !Phone.isPlausible(phone)) {
            return null;
        }
        OutboundMessage m = new OutboundMessage();
        m.setEstablishmentId(establishmentId);
        m.setChannel(channel == null ? Channel.SMS : channel);
        m.setTo(phone);
        m.setBody(body.length() > 1000 ? body.substring(0, 1000) : body);
        m.setKind(kind);
        return messages.save(m);
    }

    public OutboundMessage sms(UUID establishmentId, String phone, String body, String kind) {
        return queue(establishmentId, Channel.SMS, phone, body, kind);
    }
}

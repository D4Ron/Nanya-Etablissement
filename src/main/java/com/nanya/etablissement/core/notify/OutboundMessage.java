package com.nanya.etablissement.core.notify;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** An SMS or WhatsApp message, queued then sent by MessageSender with retries. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "outbound_messages")
public class OutboundMessage extends BaseEntity {
    /** Null for platform messages (sign-up codes). Not a tenant column: the sender works across establishments. */
    private UUID establishmentId;
    @Enumerated(EnumType.STRING)
    private Channel channel = Channel.SMS;
    @Column(name = "recipient", nullable = false, length = 20)
    private String to;
    @Column(nullable = false, length = 1000)
    private String body;
    private String kind;
    @Column(length = 10)
    private String status = "queued";
    private String providerId;
    private String error;
    private int attempts;
    private Instant sentAt;
}

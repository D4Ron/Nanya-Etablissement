package com.nanya.etablissement.support;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "support_messages")
public class TicketMessage extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Ticket ticket;
    @Column(nullable = false)
    private UUID authorId;
    private boolean fromSupport;
    @Column(nullable = false, length = 8000)
    private String body;
}

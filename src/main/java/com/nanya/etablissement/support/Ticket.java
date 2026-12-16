package com.nanya.etablissement.support;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A support request from a learner, parent or school, answered by the NECE support team. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "support_tickets")
public class Ticket extends BaseEntity {
    @Column(nullable = false, unique = true, length = 20)
    private String number;
    @Column(nullable = false)
    private UUID accountId;
    private UUID establishmentId;
    @Column(nullable = false)
    private String subject;
    /** PAYMENT, ACCESS, CONTENT, ACCOUNT, OTHER. */
    @Column(length = 20)
    private String category = "OTHER";
    /** OPEN, ANSWERED, CLOSED. */
    @Column(length = 10)
    private String status = "OPEN";
    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<TicketMessage> messages = new ArrayList<>();
}

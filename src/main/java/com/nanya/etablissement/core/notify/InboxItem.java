package com.nanya.etablissement.core.notify;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** A notification shown in the app (the bell), for one account. SMS and WhatsApp go through {@link Notifier}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "inbox_items")
public class InboxItem extends BaseEntity {

    @Column(nullable = false)
    private UUID accountId;

    /** INFO, GRADED, PAYMENT, FAMILY, SUPPORT, ANNOUNCEMENT... */
    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String message;

    /** Where the interface should open, e.g. "/learning/attempts/<id>". */
    private String link;

    /** The establishment it comes from, if any (announcements). */
    private UUID establishmentId;

    private Instant readAt;
}

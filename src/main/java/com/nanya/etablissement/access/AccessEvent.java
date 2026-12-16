package com.nanya.etablissement.access;

import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** One scan at an entrance, allowed or not. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "access_events")
public class AccessEvent extends TenantOwned {

    public enum Decision {ALLOWED, DENIED}

    @Column(nullable = false)
    private Instant scannedAt;

    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    private Badge badge;

    private UUID studentId;

    @ManyToOne(fetch = FetchType.LAZY)
    private AccessDevice device;

    /** Account of the staff member who scanned at a desk; null for a device. */
    private UUID scannedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Decision decision;

    /** GREEN, YELLOW or RED when the fees were checked. */
    @Column(length = 10)
    private String standing;

    private String message;
}

package com.nanya.etablissement.access;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A scanner at an entrance (vision device, turnstile, phone in kiosk mode). Its key is stored hashed. */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "access_devices")
public class AccessDevice extends TenantOwned {

    @Column(nullable = false)
    private String name;

    private String location;

    /** SHA-256 of the secret part of the key, in hex. */
    @Column(nullable = false, unique = true, length = 64)
    private String keyHash;

    private boolean active = true;

    private Instant lastSeenAt;
}

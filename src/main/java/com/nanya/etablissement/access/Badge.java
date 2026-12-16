package com.nanya.etablissement.access;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.Student;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** A pupil's badge card. The QR code holds {@link #code}, a random value, never the matricule. */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "badges")
public class Badge extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    private boolean active = true;

    @Column(nullable = false)
    private LocalDate issuedOn;

    private Instant revokedAt;

    private String revokeReason;
}

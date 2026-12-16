package com.nanya.etablissement.core.certification;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * A certificate (level reached in a language, programme completed...). Anyone can check it
 * with its verification code; partner universities co-sign their programmes' certificates.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "certificates")
public class Certificate extends BaseEntity {
    @Column(nullable = false, unique = true, length = 32)
    private String number;
    @Column(nullable = false, unique = true, length = 16)
    private String verificationCode;
    @Column(nullable = false)
    private UUID accountId;
    @Column(nullable = false)
    private String holderName;
    @Column(nullable = false)
    private String title;
    /** SCHOOL, LANGUES, SUCCESS, UNIVERSITY. */
    @Column(length = 20)
    private String product;
    private UUID refId;
    private Double scorePercent;
    private Instant issuedAt;
    private UUID partnerId;
    private String partnerName;
    private String partnerSignatory;
    private Instant coSignedAt;
    private Instant revokedAt;
}

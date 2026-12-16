package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A 6-digit code texted to a family phone number to create its account. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "signup_codes")
public class SignupCode extends BaseEntity {
    @Column(nullable = false, length = 20)
    private String phone;
    @Column(nullable = false)
    private String codeHash;
    private int attempts;
    private Instant expiresAt;
    private Instant usedAt;
}

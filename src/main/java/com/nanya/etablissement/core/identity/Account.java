package com.nanya.etablissement.core.identity;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * One account per person, for everything: the school back-office, the parent space and
 * the four NECE platforms. What the person may do in an establishment comes from their
 * memberships, not from the account.
 *
 * E-mail or phone (or both): many parents have no e-mail.
 */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "accounts")
public class Account extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(unique = true)
    private String email;

    /** +22890123456 */
    @Column(unique = true, length = 20)
    private String phone;

    @Column(nullable = false)
    private String passwordHash;

    /** Group administrator: every establishment, every module. */
    private boolean superAdmin;

    private boolean enabled = true;

    /** Set for temporary passwords: the account can only change its password until it does. */
    private boolean mustChangePassword;

    private Instant lastLoginAt;

    /** Carried by every token: raised with each new password, so older sessions stop working. */
    private int sessionVersion;

    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "account_platform_roles", joinColumns = @jakarta.persistence.JoinColumn(name = "account_id"))
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @jakarta.persistence.Column(name = "role")
    private java.util.Set<PlatformRole> platformRoles = new java.util.HashSet<>();

    public Account(String name, String email, String phone) {
        this.name = name;
        this.email = email == null || email.isBlank() ? null : email.trim().toLowerCase();
        this.phone = phone;
    }

    public void setPasswordHash(String passwordHash) {
        if (this.passwordHash != null) {
            sessionVersion++;
        }
        this.passwordHash = passwordHash;
    }
}

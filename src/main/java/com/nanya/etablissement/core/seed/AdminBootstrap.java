package com.nanya.etablissement.core.seed;

import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.identity.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * First start of an installation: creates the group administrator from NANYA_ADMIN_EMAIL and
 * NANYA_ADMIN_PASSWORD when no group administrator exists yet. The password must be changed at
 * the first sign-in. Once an administrator exists, these variables are ignored (remove them).
 */
@Slf4j
@Component
@Order(-10)
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AccountRepository accounts;
    private final PasswordEncoder encoder;

    @Value("${nanya.admin.email:${NANYA_ADMIN_EMAIL:}}")
    private String email;

    @Value("${nanya.admin.password:${NANYA_ADMIN_PASSWORD:}}")
    private String password;

    @Value("${nanya.admin.name:Administrateur du groupe}")
    private String name;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (accounts.existsBySuperAdminTrue()) {
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            log.warn("No group administrator yet: set NANYA_ADMIN_EMAIL and NANYA_ADMIN_PASSWORD and restart.");
            return;
        }
        if (password.length() < 8) {
            log.error("NANYA_ADMIN_PASSWORD must have 8 characters or more; no administrator created.");
            return;
        }
        Account admin = accounts.findByEmailIgnoreCase(email.trim()).orElseGet(() -> new Account(name, email.trim().toLowerCase(), null));
        admin.setSuperAdmin(true);
        admin.setPasswordHash(encoder.encode(password));
        admin.setMustChangePassword(true);
        accounts.save(admin);
        log.info("Group administrator {} created; the password must be changed at the first sign-in.", admin.getEmail());
    }
}

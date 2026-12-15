package com.nanya.platform.core.auth;

import com.nanya.platform.core.identity.Account;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

/** Who is calling. Kept small on purpose: the Account entity is not carried across the request. */
public record AuthenticatedAccount(UUID id, String name, boolean superAdmin, boolean mustChangePassword) {

    public static AuthenticatedAccount of(Account account) {
        return new AuthenticatedAccount(account.getId(), account.getName(), account.isSuperAdmin(), account.isMustChangePassword());
    }

    public static Optional<AuthenticatedAccount> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AuthenticatedAccount a ? Optional.of(a) : Optional.empty();
    }

    public static AuthenticatedAccount require() {
        return current().orElseThrow(() -> new IllegalStateException("Aucun compte connecté"));
    }
}

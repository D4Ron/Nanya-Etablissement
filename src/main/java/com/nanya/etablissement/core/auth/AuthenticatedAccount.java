package com.nanya.etablissement.core.auth;

import com.nanya.etablissement.core.identity.Account;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

/** Who is calling. Kept small on purpose: the Account entity is not carried across the request. */
public record AuthenticatedAccount(UUID id, String name, boolean superAdmin, boolean mustChangePassword,
                                   java.util.Set<com.nanya.etablissement.core.identity.PlatformRole> platformRoles) {

    public static AuthenticatedAccount of(Account account) {
        return new AuthenticatedAccount(account.getId(), account.getName(), account.isSuperAdmin(), account.isMustChangePassword(),
                java.util.Set.copyOf(account.getPlatformRoles()));
    }

    /** Platform-wide authorities: ROLE_SUPER_ADMIN and ROLE_<platform role>. */
    public java.util.List<org.springframework.security.core.authority.SimpleGrantedAuthority> platformAuthorities() {
        var list = new java.util.ArrayList<org.springframework.security.core.authority.SimpleGrantedAuthority>();
        if (superAdmin) {
            list.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
        }
        platformRoles.forEach(r -> list.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + r.name())));
        return list;
    }

    public static Optional<AuthenticatedAccount> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AuthenticatedAccount a ? Optional.of(a) : Optional.empty();
    }

    public static AuthenticatedAccount require() {
        return current().orElseThrow(() -> new IllegalStateException("Aucun compte connecté"));
    }
}

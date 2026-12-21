package com.nanya.etablissement.core.tenancy;

import tools.jackson.databind.ObjectMapper;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.ApiError;
import com.nanya.etablissement.core.identity.Membership;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.identity.PermissionRegistry;
import com.nanya.etablissement.core.identity.Role;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.*;

/**
 * Picks the establishment the request works in (header X-Establishment: <slug>), checks
 * that the caller belongs to it, and gives them the permissions of their roles there.
 * Also keeps accounts with a temporary password away from everything but changing it.
 */
public class TenantFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Establishment";

    private final EstablishmentRepository establishments;
    private final MembershipRepository memberships;
    private final PermissionRegistry permissions;
    private final ObjectMapper json;
    private final com.nanya.etablissement.core.org.Installation installation;
    private final com.nanya.etablissement.core.admin.Administrators administrators;

    public TenantFilter(EstablishmentRepository establishments, MembershipRepository memberships,
                        PermissionRegistry permissions, ObjectMapper json, com.nanya.etablissement.core.org.Installation installation,
                        com.nanya.etablissement.core.admin.Administrators administrators) {
        this.installation = installation;
        this.administrators = administrators;
        this.establishments = establishments;
        this.memberships = memberships;
        this.permissions = permissions;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            Optional<AuthenticatedAccount> caller = AuthenticatedAccount.current();

            if (caller.isPresent() && caller.get().mustChangePassword() && !allowedWithTemporaryPassword(request)) {
                refuse(request, response, HttpStatus.FORBIDDEN, "Changez d'abord votre mot de passe provisoire.");
                return;
            }

            String slug = request.getHeader(HEADER);
            if (slug != null && !slug.isBlank() && caller.isPresent()) {
                Optional<Establishment> establishment = establishments.findBySlug(slug.trim()).filter(Establishment::isActive);
                if (establishment.isEmpty()) {
                    refuse(request, response, HttpStatus.NOT_FOUND, "Établissement introuvable.");
                    return;
                }
                AuthenticatedAccount account = caller.get();
                Set<Role> roles = new TreeSet<>();
                for (Membership m : memberships.findByAccountIdAndEstablishmentIdAndActiveTrue(account.id(), establishment.get().getId())) {
                    roles.add(m.getRole());
                }
                // An administrator works in the establishments of their scope, with the permissions of their areas.
                Set<String> adminPermissions = account.superAdmin() ? Set.of()
                        : administrators.of(account.id()).map(g -> administrators.permissions(g, establishment.get().getId())).orElse(Set.of());
                if (roles.isEmpty() && !account.superAdmin() && adminPermissions.isEmpty()) {
                    refuse(request, response, HttpStatus.FORBIDDEN, "Vous n'avez pas accès à cet établissement.");
                    return;
                }
                Establishment e = establishment.get();
                TenantContext.set(new CurrentTenant(e.getId(), e.getSlug(), e.getCountry().getCode(), Set.copyOf(installation.visible(e.getModules())), roles));

                List<GrantedAuthority> authorities = new ArrayList<>();
                Set<String> granted = new TreeSet<>(account.superAdmin() ? permissions.all().keySet() : permissions.forRoles(roles));
                granted.addAll(adminPermissions);
                granted.forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
                if (!adminPermissions.isEmpty()) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                }
                roles.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r.name())));
                authorities.addAll(account.platformAuthorities());
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(account, null, authorities));
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private boolean allowedWithTemporaryPassword(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/auth/") || path.equals("/api/me") || path.equals("/api/me/password");
    }

    private void refuse(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(),
                new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, request.getRequestURI(), null));
    }
}

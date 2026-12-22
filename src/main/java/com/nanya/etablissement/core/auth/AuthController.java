package com.nanya.etablissement.core.auth;

import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.identity.AccountRepository;
import com.nanya.etablissement.core.identity.Membership;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.identity.PermissionRegistry;
import com.nanya.etablissement.core.identity.Role;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.ModuleKey;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Tag(name = "Connexion et compte")
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final com.nanya.etablissement.core.org.Installation installation;

    private final AuthService auth;
    private final AccountRepository accounts;
    private final JwtService jwt;
    private final MembershipRepository memberships;
    private final PermissionRegistry permissions;
    private final com.nanya.etablissement.core.admin.Administrators administrators;

    /** remember: this device stays signed in (nanya.session.remember-days), renewed while it is used. */
    public record LoginRequest(@NotBlank String identifier, @NotBlank String password, Boolean remember) {
    }

    public record EstablishmentAccess(UUID id, String slug, String name, String kind, String countryCode,
                                      String currencyCode, Set<ModuleKey> modules, Set<Role> roles, Set<String> permissions,
                                      boolean administered) {
    }

    /** Set when the account is an administrator: their areas (their one establishment is in "establishments", marked administered). */
    public record AdminScope(Set<com.nanya.etablissement.core.admin.AdminDomain> domains, List<String> domainLabels) {
    }

    public record Me(UUID id, String name, String email, String phone, boolean superAdmin, boolean mustChangePassword,
                     List<EstablishmentAccess> establishments, AdminScope admin) {
    }

    public record LoginResponse(String token, String tokenType, long expiresInMs, Me account) {
    }

    public record PasswordChange(@NotBlank String currentPassword, @NotBlank @Size(min = 8, message = "8 caractères au moins") String newPassword) {
    }

    @Operation(summary = "Connexion avec un e-mail ou un numéro de téléphone")
    @PostMapping("/api/auth/login")
    @Transactional
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        Account account = auth.login(request.identifier(), request.password());
        boolean remember = Boolean.TRUE.equals(request.remember());
        return new LoginResponse(jwt.issue(account.getId(), account.getSessionVersion(), remember), "Bearer", jwt.expirationMs(remember), me(account));
    }

    @Operation(summary = "Le compte connecté, ses établissements, ses rôles et les modules activés")
    @GetMapping("/api/me")
    @Transactional(readOnly = true)
    public Me me() {
        return me(accounts.findById(AuthenticatedAccount.require().id()).orElseThrow());
    }

    @Operation(summary = "Changer son mot de passe : déconnecte les autres appareils, celui-ci reçoit un nouveau jeton (X-Session-Token)")
    @PostMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody PasswordChange request, @RequestHeader("Authorization") String authorization,
                               HttpServletResponse response) {
        Account account = auth.changePassword(AuthenticatedAccount.require(), request.currentPassword(), request.newPassword());
        JwtService.Session session = jwt.session(authorization.substring(7));
        response.setHeader(JwtService.RENEWED, jwt.issue(account.getId(), account.getSessionVersion(), session != null && session.remembered()));
    }

    private Me me(Account account) {
        Map<UUID, List<Membership>> byEstablishment = new LinkedHashMap<>();
        for (Membership m : memberships.findByAccountIdAndActiveTrue(account.getId())) {
            byEstablishment.computeIfAbsent(m.getEstablishment().getId(), k -> new ArrayList<>()).add(m);
        }
        List<EstablishmentAccess> access = new ArrayList<>();
        byEstablishment.values().forEach(list -> {
            Establishment e = list.get(0).getEstablishment();
            Set<Role> roles = new TreeSet<>();
            list.forEach(m -> roles.add(m.getRole()));
            access.add(new EstablishmentAccess(e.getId(), e.getSlug(), e.getName(), e.getKind().name(), e.getCountry().getCode(),
                    e.getCountry().getCurrencyCode(), new TreeSet<>(installation.visible(e.getModules())), roles, permissions.forRoles(roles), false));
        });
        // An administrator also reaches the establishment they are attached to, with the permissions of their areas.
        AdminScope admin = null;
        var grant = account.isSuperAdmin() ? java.util.Optional.<com.nanya.etablissement.core.admin.AdminGrant>empty() : administrators.of(account.getId());
        if (grant.isPresent()) {
            var g = grant.get();
            admin = new AdminScope(new TreeSet<>(g.getDomains()), g.getDomains().stream().sorted().map(d -> d.label()).toList());
            var place = administrators.place(g);
            if (place.isPresent()) {
                Establishment e = place.get();
                Set<String> extra = administrators.permissions(g, e.getId());
                int i = indexOf(access, e.getId());
                if (i >= 0) {
                    EstablishmentAccess a = access.get(i);
                    Set<String> merged = new TreeSet<>(a.permissions());
                    merged.addAll(extra);
                    access.set(i, new EstablishmentAccess(a.id(), a.slug(), a.name(), a.kind(), a.countryCode(), a.currencyCode(), a.modules(), a.roles(), merged, true));
                } else {
                    access.add(new EstablishmentAccess(e.getId(), e.getSlug(), e.getName(), e.getKind().name(), e.getCountry().getCode(),
                            e.getCountry().getCurrencyCode(), new TreeSet<>(installation.visible(e.getModules())), Set.of(), extra, true));
                }
            }
        }
        return new Me(account.getId(), account.getName(), account.getEmail(), account.getPhone(), account.isSuperAdmin(),
                account.isMustChangePassword(), access, admin);
    }

    private static int indexOf(List<EstablishmentAccess> list, UUID id) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }
}

package com.nanya.etablissement.core.identity;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.common.Phone;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Who has access to the current establishment, with which role. */
@Tag(name = "Accès du personnel")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MembershipRepository memberships;
    private final AccountRepository accounts;
    private final EstablishmentRepository establishments;
    private final PasswordEncoder encoder;
    private final com.nanya.etablissement.core.admin.Administrators administrators;
    private final PermissionRegistry permissions;

    public record MemberDto(UUID id, UUID accountId, String name, String email, String phone, Role role, String roleLabel, boolean active) {
        static MemberDto from(Membership m) {
            Account a = m.getAccount();
            return new MemberDto(m.getId(), a.getId(), a.getName(), a.getEmail(), a.getPhone(), m.getRole(), m.getRole().label(), m.isActive());
        }
    }

    /** One role ({@code role}) or several ({@code roles}): a person can hold several roles here. */
    public record AddRequest(@NotBlank String name, @Email String email, String phone, Role role, java.util.Set<Role> roles) {
        java.util.Set<Role> all() {
            java.util.Set<Role> set = java.util.EnumSet.noneOf(Role.class);
            if (role != null) {
                set.add(role);
            }
            if (roles != null) {
                set.addAll(roles);
            }
            return set;
        }
    }

    /** temporaryPassword is only set when a new account was created: hand it over in person. */
    public record AddResponse(MemberDto member, List<MemberDto> members, boolean accountCreated, String temporaryPassword) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('members.view')")
    public List<MemberDto> list() {
        return memberships.findByEstablishmentIdOrderByAccountNameAsc(TenantContext.require().id()).stream().map(MemberDto::from).toList();
    }

    @Operation(summary = "Donner un rôle à une personne (crée son compte si elle n'en a pas)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @PreAuthorize("hasAuthority('members.manage')")
    public AddResponse add(@Valid @RequestBody AddRequest request) {
        Establishment establishment = establishments.findById(TenantContext.require().id()).orElseThrow();
        String email = request.email() == null || request.email().isBlank() ? null : request.email().trim().toLowerCase();
        String phone = Phone.normalize(request.phone(), establishment.getCountry().getPhonePrefix());
        if (request.all().isEmpty()) {
            throw new BadRequestException("Choisissez au moins un rôle.");
        }
        if (email == null && phone == null) {
            throw new BadRequestException("Indiquez un e-mail ou un numéro de téléphone.");
        }
        if (phone != null && !Phone.isPlausible(phone)) {
            throw new BadRequestException("Numéro de téléphone invalide.");
        }

        Optional<Account> existing = Optional.ofNullable(email).flatMap(accounts::findByEmailIgnoreCase)
                .or(() -> Optional.ofNullable(phone).flatMap(accounts::findByPhone));
        String temporaryPassword = null;
        Account account;
        if (existing.isPresent()) {
            account = existing.get();
        } else {
            account = new Account(request.name().trim(), email, phone);
            temporaryPassword = temporaryPassword();
            account.setPasswordHash(encoder.encode(temporaryPassword));
            account.setMustChangePassword(true);
            account = accounts.save(account);
        }

        guardAdministratorGrants(account, request.all());
        guard(account);

        List<MemberDto> added = new java.util.ArrayList<>();
        for (Role role : request.all()) {
            Membership membership = memberships.findByAccountIdAndEstablishmentIdAndRole(account.getId(), establishment.getId(), role)
                    .orElseGet(() -> new Membership(null, establishment, role));
            if (membership.getAccount() == null) {
                membership.setAccount(account);
            }
            membership.setActive(true);
            added.add(MemberDto.from(memberships.save(membership)));
        }
        return new AddResponse(added.get(0), added, existing.isEmpty(), temporaryPassword);
    }

    @Operation(summary = "Retirer un accès (le compte reste, l'historique aussi)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    @PreAuthorize("hasAuthority('members.manage')")
    public void revoke(@PathVariable UUID id) {
        Membership membership = memberships.findByIdAndEstablishmentId(id, TenantContext.require().id())
                .orElseThrow(() -> new NotFoundException("Accès introuvable"));
        if (membership.getAccount().getId().equals(AuthenticatedAccount.require().id()) && membership.getRole() == Role.DIRECTOR) {
            throw new BadRequestException("Vous ne pouvez pas retirer votre propre accès de direction.");
        }
        guard(membership.getAccount());
        membership.setActive(false);
    }

    public record ResetResponse(String name, String temporaryPassword) {
    }

    @Operation(summary = "Mot de passe oublié : nouveau mot de passe provisoire, à remettre en main propre")
    @PostMapping("/{id}/reset-password")
    @Transactional
    @PreAuthorize("hasAuthority('members.manage')")
    public ResetResponse resetPassword(@PathVariable UUID id) {
        Membership membership = memberships.findByIdAndEstablishmentId(id, TenantContext.require().id())
                .orElseThrow(() -> new NotFoundException("Accès introuvable"));
        Account account = membership.getAccount();
        guard(account);
        String temporaryPassword = temporaryPassword();
        account.setPasswordHash(encoder.encode(temporaryPassword));
        account.setMustChangePassword(true);
        return new ResetResponse(account.getName(), temporaryPassword);
    }

    /**
     * Super administrators and administrators are managed by a super administrator only (Administrateurs
     * screen): nobody else may change their roles or their password, which would be a way around their scope.
     */
    private void guard(Account target) {
        if (AuthenticatedAccount.require().superAdmin()) {
            return;
        }
        if (target.isSuperAdmin() || administrators.isAdministrator(target.getId())) {
            throw new ForbiddenException("Ce compte est un compte d'administration : seul un super administrateur peut le modifier.");
        }
    }

    /**
     * An administrator hands out only what they hold here, and never to themselves: otherwise an
     * administrator of enrolment could make themselves accountant and leave their scope.
     */
    private void guardAdministratorGrants(Account target, java.util.Set<Role> roles) {
        AuthenticatedAccount caller = AuthenticatedAccount.require();
        if (caller.superAdmin() || !administrators.isAdministrator(caller.id())) {
            return;
        }
        if (target.getId().equals(caller.id())) {
            throw new ForbiddenException("Un administrateur ne peut pas se donner de rôle à lui-même.");
        }
        java.util.Set<String> held = new java.util.HashSet<>();
        org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getAuthorities()
                .forEach(a -> held.add(a.getAuthority()));
        for (Role role : roles) {
            java.util.Set<String> needed = new java.util.TreeSet<>(permissions.forRoles(java.util.Set.of(role)));
            needed.removeAll(held);
            if (!needed.isEmpty()) {
                throw new ForbiddenException("Le rôle « " + role.label() + " » donne des droits qui sortent de votre périmètre d'administration.");
            }
        }
    }

    /** For modules that create a person's access then attach their own file to the account. */
    public Account account(UUID id) {
        return accounts.findById(id).orElseThrow();
    }

    public static String temporaryPassword() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}

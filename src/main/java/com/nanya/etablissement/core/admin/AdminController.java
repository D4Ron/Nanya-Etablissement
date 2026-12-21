package com.nanya.etablissement.core.admin;

import com.nanya.etablissement.core.audit.AuditService;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.common.Phone;
import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.identity.AccountRepository;
import com.nanya.etablissement.core.identity.MemberController;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The super administrators' screen: who administers the group. A super administrator has every
 * establishment and every permission; an administrator has the areas and establishments chosen here.
 * Only a super administrator reaches these endpoints.
 */
@Tag(name = "Administrateurs")
@RestController
@RequestMapping("/api/admins")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminController {

    private final Administrators administrators;
    private final Administrators.Repo grants;
    private final AccountRepository accounts;
    private final EstablishmentRepository establishments;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public record DomainDto(AdminDomain key, String label, String description, Set<String> permissions) {
    }

    public record Place(UUID id, String slug, String name) {
        static Place of(Establishment e) {
            return new Place(e.getId(), e.getSlug(), e.getName());
        }
    }

    public record SuperAdminDto(UUID accountId, String name, String email, String phone, Instant lastLoginAt, boolean you) {
    }

    public record AdminDto(UUID accountId, String name, String email, String phone, Instant lastLoginAt,
                           Set<AdminDomain> domains, List<String> domainLabels, boolean allEstablishments, List<Place> establishments, String note) {
    }

    public record Overview(List<DomainDto> domains, List<Place> establishments, List<SuperAdminDto> superAdmins, List<AdminDto> admins) {
    }

    public record Scope(Set<AdminDomain> domains, boolean allEstablishments, Set<UUID> establishmentIds, String note) {
    }

    public record CreateAdmin(@NotBlank String name, @Email String email, String phone, Set<AdminDomain> domains,
                              boolean allEstablishments, Set<UUID> establishmentIds, String note) {
    }

    public record CreateSuperAdmin(@NotBlank String name, @Email String email, String phone) {
    }

    /** temporaryPassword is set only when the account was created here: hand it over in person. */
    public record Created(UUID accountId, String name, boolean accountCreated, String temporaryPassword) {
    }

    public record Reset(String name, String temporaryPassword) {
    }

    @Operation(summary = "Super administrateurs, administrateurs, domaines et établissements")
    @GetMapping
    @Transactional(readOnly = true)
    public Overview overview() {
        UUID me = AuthenticatedAccount.require().id();
        List<DomainDto> domains = Arrays.stream(AdminDomain.values())
                .map(d -> new DomainDto(d, d.label(), d.description(), administrators.permissions(EnumSet.of(d)))).toList();
        List<Place> places = establishments.findAll().stream().filter(Establishment::isActive)
                .sorted(Comparator.comparing(Establishment::getName)).map(Place::of).toList();
        List<SuperAdminDto> supers = accounts.findBySuperAdminTrueOrderByNameAsc().stream()
                .map(a -> new SuperAdminDto(a.getId(), a.getName(), a.getEmail(), a.getPhone(), a.getLastLoginAt(), a.getId().equals(me))).toList();
        List<AdminDto> admins = grants.findAll().stream().map(this::dto)
                .sorted(Comparator.comparing(AdminDto::name, String.CASE_INSENSITIVE_ORDER)).toList();
        return new Overview(domains, places, supers, admins);
    }

    @Operation(summary = "Nommer un administrateur (crée son compte s'il n'en a pas)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Created create(@Valid @RequestBody CreateAdmin request) {
        Scope scope = new Scope(request.domains(), request.allEstablishments(), request.establishmentIds(), request.note());
        Set<Establishment> places = check(scope);
        Found found = findOrCreate(request.name(), request.email(), request.phone(), places);
        Account account = found.account();
        if (account.isSuperAdmin()) {
            throw new BadRequestException("Cette personne est déjà super administrateur : elle a déjà tous les droits.");
        }
        if (grants.findByAccountId(account.getId()).isPresent()) {
            throw new BadRequestException("Cette personne est déjà administrateur : modifiez son périmètre.");
        }
        AdminGrant grant = new AdminGrant(account);
        grant.setGrantedBy(AuthenticatedAccount.require().id());
        apply(grant, scope, places);
        grants.save(grant);
        audit.record(null, "created", "AdminGrant", account.getId().toString(), describe(grant));
        return new Created(account.getId(), account.getName(), found.created(), found.temporaryPassword());
    }

    @Operation(summary = "Changer les domaines ou les établissements d'un administrateur")
    @PutMapping("/{accountId}")
    @Transactional
    public AdminDto update(@PathVariable UUID accountId, @RequestBody Scope scope) {
        AdminGrant grant = grants.findByAccountId(accountId).orElseThrow(() -> new NotFoundException("Administrateur introuvable"));
        Map<String, Object> before = describe(grant);
        apply(grant, scope, check(scope));
        audit.record(null, "updated", "AdminGrant", accountId.toString(), Map.of("before", before, "after", describe(grant)));
        return dto(grant);
    }

    @Operation(summary = "Retirer les droits d'administrateur (le compte et ses rôles dans les établissements restent)")
    @DeleteMapping("/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void revoke(@PathVariable UUID accountId) {
        AdminGrant grant = grants.findByAccountId(accountId).orElseThrow(() -> new NotFoundException("Administrateur introuvable"));
        audit.record(null, "deleted", "AdminGrant", accountId.toString(), describe(grant));
        grants.delete(grant);
    }

    @Operation(summary = "Nommer un super administrateur (tous les établissements, tous les droits)")
    @PostMapping("/super")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Created promote(@Valid @RequestBody CreateSuperAdmin request) {
        Found found = findOrCreate(request.name(), request.email(), request.phone(), Set.of());
        Account account = found.account();
        if (account.isSuperAdmin()) {
            throw new BadRequestException("Cette personne est déjà super administrateur.");
        }
        // A super administrator has everything: a narrower administrator scope would only confuse.
        grants.findByAccountId(account.getId()).ifPresent(grants::delete);
        account.setSuperAdmin(true);
        audit.record(null, "created", "SuperAdmin", account.getId().toString(), Map.of("name", account.getName()));
        return new Created(account.getId(), account.getName(), found.created(), found.temporaryPassword());
    }

    @Operation(summary = "Retirer les droits de super administrateur")
    @DeleteMapping("/super/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void demote(@PathVariable UUID accountId) {
        Account account = accounts.findById(accountId).filter(Account::isSuperAdmin)
                .orElseThrow(() -> new NotFoundException("Super administrateur introuvable"));
        if (account.getId().equals(AuthenticatedAccount.require().id())) {
            throw new BadRequestException("Vous ne pouvez pas retirer vos propres droits : demandez à un autre super administrateur.");
        }
        if (accounts.countBySuperAdminTrue() <= 1) {
            throw new BadRequestException("Il faut au moins un super administrateur.");
        }
        account.setSuperAdmin(false);
        audit.record(null, "deleted", "SuperAdmin", account.getId().toString(), Map.of("name", account.getName()));
    }

    @Operation(summary = "Nouveau mot de passe provisoire pour un administrateur ou un super administrateur")
    @PostMapping("/{accountId}/reset-password")
    @Transactional
    public Reset resetPassword(@PathVariable UUID accountId) {
        Account account = accounts.findById(accountId).orElseThrow(() -> new NotFoundException("Compte introuvable"));
        if (!account.isSuperAdmin() && grants.findByAccountId(accountId).isEmpty()) {
            throw new NotFoundException("Ce compte n'est pas un compte d'administration.");
        }
        if (account.getId().equals(AuthenticatedAccount.require().id())) {
            throw new BadRequestException("Changez votre propre mot de passe depuis Mon compte.");
        }
        String password = MemberController.temporaryPassword();
        account.setPasswordHash(encoder.encode(password));
        account.setMustChangePassword(true);
        audit.record(null, "updated", "Account", account.getId().toString(), Map.of("password", "provisoire"));
        return new Reset(account.getName(), password);
    }

    // -----------------------------------------------------------------------------------

    private Set<Establishment> check(Scope scope) {
        if (scope.domains() == null || scope.domains().isEmpty()) {
            throw new BadRequestException("Choisissez au moins un domaine.");
        }
        Set<Establishment> places = new HashSet<>();
        if (!scope.allEstablishments()) {
            if (scope.establishmentIds() == null || scope.establishmentIds().isEmpty()) {
                throw new BadRequestException("Choisissez au moins un établissement, ou tous.");
            }
            for (UUID id : scope.establishmentIds()) {
                places.add(establishments.findById(id).orElseThrow(() -> new BadRequestException("Établissement inconnu.")));
            }
        }
        return places;
    }

    private void apply(AdminGrant grant, Scope scope, Set<Establishment> places) {
        grant.setDomains(EnumSet.copyOf(scope.domains()));
        grant.setAllEstablishments(scope.allEstablishments());
        grant.getEstablishments().clear();
        grant.getEstablishments().addAll(places);
        grant.setNote(scope.note() == null || scope.note().isBlank() ? null : scope.note().trim());
    }

    private record Found(Account account, boolean created, String temporaryPassword) {
    }

    private Found findOrCreate(String name, String rawEmail, String rawPhone, Set<Establishment> places) {
        String email = rawEmail == null || rawEmail.isBlank() ? null : rawEmail.trim().toLowerCase();
        // A local number is read with the country of the first establishment chosen (or of the group's first one).
        String prefix = places.stream().findFirst().or(() -> establishments.findAll().stream().findFirst())
                .map(e -> e.getCountry().getPhonePrefix()).orElse(null);
        String phone = Phone.normalize(rawPhone, prefix);
        if (email == null && phone == null) {
            throw new BadRequestException("Indiquez un e-mail ou un numéro de téléphone.");
        }
        if (phone != null && !Phone.isPlausible(phone)) {
            throw new BadRequestException("Numéro de téléphone invalide.");
        }
        Optional<Account> existing = Optional.ofNullable(email).flatMap(accounts::findByEmailIgnoreCase)
                .or(() -> Optional.ofNullable(phone).flatMap(accounts::findByPhone));
        if (existing.isPresent()) {
            return new Found(existing.get(), false, null);
        }
        Account account = new Account(name.trim(), email, phone);
        String password = MemberController.temporaryPassword();
        account.setPasswordHash(encoder.encode(password));
        account.setMustChangePassword(true);
        return new Found(accounts.save(account), true, password);
    }

    private AdminDto dto(AdminGrant g) {
        Account a = g.getAccount();
        List<Place> places = g.isAllEstablishments() ? List.of()
                : g.getEstablishments().stream().sorted(Comparator.comparing(Establishment::getName)).map(Place::of).toList();
        return new AdminDto(a.getId(), a.getName(), a.getEmail(), a.getPhone(), a.getLastLoginAt(), new TreeSet<>(g.getDomains()),
                g.getDomains().stream().sorted().map(AdminDomain::label).toList(), g.isAllEstablishments(), places, g.getNote());
    }

    private static Map<String, Object> describe(AdminGrant g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("account", g.getAccount().getName());
        m.put("domains", new TreeSet<>(g.getDomains()));
        m.put("establishments", g.isAllEstablishments() ? "tous" : new TreeSet<>(g.getEstablishments().stream().map(Establishment::getSlug).toList()));
        return m;
    }
}

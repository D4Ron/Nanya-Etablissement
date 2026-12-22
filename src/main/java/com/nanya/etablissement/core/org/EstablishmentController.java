package com.nanya.etablissement.core.org;

import com.nanya.etablissement.core.audit.AuditService;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.geo.CountryRepository;
import com.nanya.etablissement.core.identity.Membership;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Tag(name = "Établissements et modules")
@RestController
@RequestMapping("/api/establishments")
@RequiredArgsConstructor
public class EstablishmentController {

    private final EstablishmentRepository establishments;
    private final SchoolGroupRepository groups;
    private final CountryRepository countries;
    private final MembershipRepository memberships;
    private final AuditService audit;
    private final Installation installation;
    private final com.nanya.etablissement.core.admin.Administrators administrators;

    public record ModuleDto(ModuleKey key, String label, String description, Set<ModuleKey> requires) {
    }

    public record EstablishmentDto(UUID id, String slug, String name, String shortName, EstablishmentKind kind,
                                   String countryCode, String currencyCode, String city, String address, String phone,
                                   String email, boolean active, Set<ModuleKey> modules) {
        static EstablishmentDto from(Establishment e, Set<ModuleKey> modules) {
            return new EstablishmentDto(e.getId(), e.getSlug(), e.getName(), e.getShortName(), e.getKind(),
                    e.getCountry().getCode(), e.getCountry().getCurrencyCode(), e.getCity(), e.getAddress(), e.getPhone(),
                    e.getEmail(), e.isActive(), new TreeSet<>(modules));
        }
    }

    public record CreateRequest(@NotBlank String name, @NotBlank @Pattern(regexp = "[a-z0-9-]{2,80}", message = "minuscules, chiffres et tirets") String slug,
                                @NotNull EstablishmentKind kind, @NotBlank String countryCode, String city,
                                String matriculePrefix, Set<ModuleKey> modules) {
    }

    public record UpdateRequest(@NotBlank String name, String shortName, String city, String address, String phone, String email) {
    }

    @Operation(summary = "Les modules qui existent, avec leurs dépendances")
    @GetMapping("/modules")
    public List<ModuleDto> modules() {
        return Arrays.stream(ModuleKey.values()).filter(installation::offers)
                .map(m -> new ModuleDto(m, m.label(), m.description(), m.requires())).toList();
    }

    @Operation(summary = "Les établissements du compte : tous pour un super administrateur, ceux de son périmètre pour un administrateur")
    @GetMapping
    @Transactional(readOnly = true)
    public List<EstablishmentDto> list() {
        AuthenticatedAccount caller = AuthenticatedAccount.require();
        if (caller.superAdmin()) {
            return establishments.findAll().stream().map(this::dto).toList();
        }
        Map<UUID, EstablishmentDto> mine = new LinkedHashMap<>();
        for (Membership m : memberships.findByAccountIdAndActiveTrue(caller.id())) {
            mine.putIfAbsent(m.getEstablishment().getId(), dto(m.getEstablishment()));
        }
        administrators.of(caller.id()).ifPresent(g -> administrators.place(g).ifPresent(e -> mine.putIfAbsent(e.getId(), dto(e))));
        return List.copyOf(mine.values());
    }

    @Operation(summary = "L'établissement choisi (en-tête X-Establishment)")
    @GetMapping("/current")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('establishment.view')")
    public EstablishmentDto current() {
        return dto(currentEntity());
    }

    @PutMapping("/current")
    @Transactional
    @PreAuthorize("hasAuthority('establishment.update')")
    public EstablishmentDto update(@Valid @RequestBody UpdateRequest request) {
        Establishment e = currentEntity();
        e.setName(request.name().trim());
        e.setShortName(request.shortName());
        e.setCity(request.city());
        e.setAddress(request.address());
        e.setPhone(request.phone());
        e.setEmail(request.email());
        return dto(e);
    }

    @Operation(summary = "Créer un établissement (super administrateur)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public EstablishmentDto create(@Valid @RequestBody CreateRequest request) {
        if (establishments.existsBySlug(request.slug())) {
            throw new BadRequestException("Cette adresse (slug) est déjà prise.");
        }
        Establishment e = new Establishment();
        e.setGroup(groups.findAll().stream().findFirst().orElseGet(() -> groups.save(new SchoolGroup("Groupe Nanya"))));
        e.setCountry(countries.findByCode(request.countryCode().toUpperCase())
                .orElseThrow(() -> new BadRequestException("Pays inconnu : " + request.countryCode())));
        e.setName(request.name().trim());
        e.setSlug(request.slug());
        e.setKind(request.kind());
        e.setCity(request.city());
        e.setMatriculePrefix(request.matriculePrefix());
        // Without a choice, a new establishment gets what the installation offers, except badges and
        // access control, which need hardware and are switched on deliberately.
        e.setModulesWithDependencies(request.modules() == null
                ? installation.modules().stream().filter(m -> m != ModuleKey.ACCESS).collect(java.util.stream.Collectors.toSet())
                : offered(request.modules()));
        return dto(establishments.save(e));
    }

    @Operation(summary = "Activer ou désactiver des modules (super administrateur)")
    @PutMapping("/{slug}/modules")
    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public EstablishmentDto setModules(@PathVariable String slug, @RequestBody Set<ModuleKey> modules) {
        Establishment e = establishments.findBySlug(slug).orElseThrow(() -> new NotFoundException("Établissement introuvable"));
        Set<ModuleKey> before = new TreeSet<>(e.getModules());
        e.setModulesWithDependencies(offered(modules));
        audit.record(e.getId(), "updated", "Establishment", e.getId().toString(),
                Map.of("modules", List.of(before, new TreeSet<>(e.getModules()))));
        return dto(e);
    }

    private EstablishmentDto dto(Establishment e) {
        return EstablishmentDto.from(e, installation.visible(e.getModules()));
    }

    private Set<ModuleKey> offered(Set<ModuleKey> wanted) {
        for (ModuleKey m : wanted) {
            if (!installation.offers(m)) {
                throw new BadRequestException("Module inconnu : " + m);
            }
        }
        return wanted;
    }

    private Establishment currentEntity() {
        return establishments.findById(TenantContext.require().id()).orElseThrow();
    }
}

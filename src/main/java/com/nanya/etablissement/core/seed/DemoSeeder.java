package com.nanya.etablissement.core.seed;

import com.nanya.etablissement.core.geo.CountryRepository;
import com.nanya.etablissement.core.identity.*;
import com.nanya.etablissement.core.org.*;
import com.nanya.etablissement.core.tenancy.CurrentTenant;
import com.nanya.etablissement.core.tenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Demo data, same names as the Établissement demo: "tokoin" (school, Lomé, XOF) and
 * "bujumbura" (university, BIF). Accounts *@nanya.test, password "password".
 * Modules add their own demo data with a higher @Order.
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "nanya.seed.demo", havingValue = "true")
public class DemoSeeder implements ApplicationRunner {

    private final SchoolGroupRepository groups;
    private final CountryRepository countries;
    private final EstablishmentRepository establishments;
    private final AccountRepository accounts;
    private final MembershipRepository memberships;
    private final CampusRepository campuses;
    private final PasswordEncoder encoder;
    private final com.nanya.etablissement.core.admin.Administrators.Repo adminGrants;

    @Override
    public void run(ApplicationArguments args) {
        if (establishments.existsBySlug("tokoin")) {
            return;
        }
        SchoolGroup group = groups.save(new SchoolGroup("Groupe Nanya"));

        Establishment tokoin = establishment(group, "TG", "Groupe Scolaire Nanya — Tokoin", "Nanya Tokoin", "tokoin", EstablishmentKind.SCHOOL, "Lomé", "NY",
                Set.of(ModuleKey.SCHOOL, ModuleKey.ACADEMICS, ModuleKey.FINANCE, ModuleKey.PRESCHOOL, ModuleKey.ACCESS, ModuleKey.LEARNING));
        Establishment bujumbura = establishment(group, "BI", "Université Nanya de Bujumbura", "UN Bujumbura", "bujumbura", EstablishmentKind.UNIVERSITY, "Bujumbura", "NB",
                Set.of(ModuleKey.SCHOOL, ModuleKey.ACADEMICS, ModuleKey.FINANCE, ModuleKey.UNIVERSITY));

        Account admin = account("Super administrateur", "admin@nanya.test", null);
        admin.setSuperAdmin(true);
        accounts.save(admin);

        member(account("Afi Dogbé", "direction@nanya.test", "+22890000001"), tokoin, Role.DIRECTOR);
        member(account("Rachid Tcha-Gnim", "secretariat@nanya.test", null), tokoin, Role.SECRETARY);
        member(account("Mawuena Amouzou", "comptabilite@nanya.test", null), tokoin, Role.ACCOUNTANT);
        member(account("Kokou Amouzou", "k.amouzou@nanya.test", null), tokoin, Role.TEACHER);
        member(account("Ama Mensah", "parent@nanya.test", "+22891234567"), tokoin, Role.PARENT);
        // Two roles: works at the reception (scans badges) and is the father of Komla ADJAVON.
        Account kodjo = account("Kodjo Adjavon", "accueil@nanya.test", "+22890445566");
        member(kodjo, tokoin, Role.GATEKEEPER);
        member(kodjo, tokoin, Role.PARENT);
        member(account("Jean-Paul Bizimana", "direction.bujumbura@nanya.test", null), bujumbura, Role.DIRECTOR);
        member(account("Service académique", "academique.bujumbura@nanya.test", null), bujumbura, Role.ACADEMIC_OFFICER);

        // An administrator in charge of finance, attached to both establishments, with read access to the rest.
        var financeAdmin = new com.nanya.etablissement.core.admin.AdminGrant(account("Yawa Kpodar", "admin.finances@nanya.test", null));
        financeAdmin.getEstablishments().addAll(Set.of(tokoin, bujumbura));
        financeAdmin.setDomains(java.util.EnumSet.of(com.nanya.etablissement.core.admin.AdminDomain.FINANCE,
                com.nanya.etablissement.core.admin.AdminDomain.SUPERVISION));
        financeAdmin.setNote("Direction financière du groupe");
        adminGrants.save(financeAdmin);

        // Campuses are establishment-owned rows: they are saved inside their establishment.
        TenantContext.run(tenant(tokoin), () -> campuses.save(new Campus("Campus principal", "Lomé")));
        TenantContext.run(tenant(bujumbura), () -> {
            campuses.save(new Campus("Campus Rohero", "Bujumbura"));
            return campuses.save(new Campus("Campus Kinindo", "Bujumbura"));
        });
        log.info("Données de démonstration créées (mot de passe : password)");
    }

    private Establishment establishment(SchoolGroup group, String country, String name, String shortName, String slug,
                                        EstablishmentKind kind, String city, String prefix, Set<ModuleKey> modules) {
        Establishment e = new Establishment();
        e.setGroup(group);
        e.setCountry(countries.findByCode(country).orElseThrow());
        e.setName(name);
        e.setShortName(shortName);
        e.setSlug(slug);
        e.setKind(kind);
        e.setCity(city);
        e.setMatriculePrefix(prefix);
        e.setModulesWithDependencies(modules);
        return establishments.save(e);
    }

    private Account account(String name, String email, String phone) {
        Account account = new Account(name, email, phone);
        account.setPasswordHash(encoder.encode("password"));
        return accounts.save(account);
    }

    private void member(Account account, Establishment establishment, Role role) {
        memberships.save(new Membership(account, establishment, role));
    }

    private CurrentTenant tenant(Establishment e) {
        return new CurrentTenant(e.getId(), e.getSlug(), e.getCountry().getCode(), Set.copyOf(e.getModules()), Set.of());
    }
}

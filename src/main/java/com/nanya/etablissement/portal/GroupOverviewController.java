package com.nanya.etablissement.portal;

import com.nanya.etablissement.core.admin.AdminGrant;
import com.nanya.etablissement.core.admin.Administrators;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.org.Installation;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.Tenants;
import com.nanya.etablissement.finance.FeeStanding;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Every establishment the caller administers, side by side: all of them for a super
 * administrator, those of their scope for an administrator. Nobody else.
 */
@Tag(name = "Vue du groupe")
@RestController
@RequestMapping("/api/group")
@RequiredArgsConstructor
public class GroupOverviewController {

    private final EstablishmentRepository establishments;
    private final Administrators administrators;
    private final DashboardController dashboard;
    private final FeeStanding standing;
    private final Tenants tenants;
    private final Installation installation;

    /** latePupils is null where the caller cannot see fees or finance is off. */
    public record Row(String slug, String name, String kind, String city, Set<ModuleKey> modules,
                      Map<String, Object> figures, Long latePupils) {
    }

    @Operation(summary = "Les chiffres clés de chaque établissement administré")
    @GetMapping("/overview")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<Row> overview() {
        AuthenticatedAccount caller = AuthenticatedAccount.require();
        Optional<AdminGrant> grant = caller.superAdmin() ? Optional.empty() : administrators.of(caller.id());
        if (!caller.superAdmin() && grant.isEmpty()) {
            throw new ForbiddenException("Réservé aux administrateurs.");
        }
        List<Establishment> reach = caller.superAdmin()
                ? establishments.findAll().stream().filter(Establishment::isActive).sorted(Comparator.comparing(Establishment::getName)).toList()
                : administrators.scope(grant.get());
        LocalDate today = LocalDate.now();
        return reach.stream().map(e -> {
            Set<ModuleKey> modules = new TreeSet<>(installation.visible(e.getModules()));
            boolean seesFees = modules.contains(ModuleKey.FINANCE)
                    && (caller.superAdmin() || administrators.permissions(grant.get(), e.getId()).contains("billing.view"));
            Long late = seesFees
                    ? tenants.inside(tenants.byId(e.getId()), () -> standing.all(today).stream().filter(s -> s.level() == FeeStanding.Level.RED).count())
                    : null;
            return new Row(e.getSlug(), e.getName(), e.getKind().name(), e.getCity(), modules, dashboard.figures(e.getId()), late);
        }).toList();
    }
}

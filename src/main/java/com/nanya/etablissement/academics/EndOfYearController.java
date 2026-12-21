package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.EndOfYearReport.*;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.CurrentTenant;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.core.tenancy.Tenants;
import com.nanya.etablissement.school.CycleType;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.text.Normalizer;
import java.util.*;

/** End-of-year exam report ("rapport de compo") of the establishment, or of every school of the group. */
@RestController
@RequestMapping("/api/academics")
@RequiresModule(ModuleKey.ACADEMICS)
@RequiredArgsConstructor
public class EndOfYearController {

    private final EndOfYearReport reports;
    private final EstablishmentRepository establishments;
    private final Tenants tenants;
    private final TransactionTemplate transactions;
    private final com.nanya.etablissement.core.admin.Administrators administrators;

    @Operation(summary = "Rapport de fin d'année : inscrits, absents, abandons, composés, admis, échoués, fourchettes de notes")
    @GetMapping("/end-of-year-report")
    @PreAuthorize("hasAuthority('grades.view')")
    public Report report(@RequestParam(required = false) CycleType cycle, @RequestParam(defaultValue = "0") int period,
                         @RequestParam(defaultValue = "true") boolean compositionsOnly,
                         @RequestParam(defaultValue = "false") boolean group) {
        return build(cycle, period, compositionsOnly, group);
    }

    @Operation(summary = "Le même rapport en classeur Excel (feuilles RAPPORT et FOURCHETTE)")
    @GetMapping(value = "/end-of-year-report.xlsx", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @PreAuthorize("hasAuthority('grades.view')")
    public ResponseEntity<byte[]> workbook(@RequestParam(required = false) CycleType cycle, @RequestParam(defaultValue = "0") int period,
                                           @RequestParam(defaultValue = "true") boolean compositionsOnly,
                                           @RequestParam(defaultValue = "false") boolean group) throws IOException {
        Report r = build(cycle, period, compositionsOnly, group);
        String file = slug("rapport-" + (r.establishments().size() == 1 ? r.establishments().get(0).establishment() : "groupe")
                + "-" + r.cycle() + "-" + r.scope() + "-" + r.year()) + ".xlsx";
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file + "\"")
                .header(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .body(EndOfYearWorkbook.build(r));
    }

    private Report build(CycleType cycle, int period, boolean compositionsOnly, boolean group) {
        if (period < 0) {
            throw new IllegalArgumentException("Période inconnue");
        }
        CycleType type = cycle == null ? reports.defaultCycle() : cycle;
        Options o = new Options(type, period, compositionsOnly);
        String[] labels = reports.labels(o);
        List<EstablishmentReport> rows = new ArrayList<>();
        if (!group) {
            Establishment here = establishments.findById(TenantContext.id()).orElseThrow();
            rows.add(reports.compute(here.getName(), o));
        } else {
            // Every school of the group for a super administrator; for an administrator, the schools of
            // their scope where their areas include seeing marks.
            AuthenticatedAccount caller = AuthenticatedAccount.require();
            var grant = caller.superAdmin() ? java.util.Optional.<com.nanya.etablissement.core.admin.AdminGrant>empty() : administrators.of(caller.id());
            if (!caller.superAdmin() && grant.isEmpty()) {
                throw new ForbiddenException("Réservé aux administrateurs");
            }
            java.util.function.Predicate<Establishment> reachable = e -> caller.superAdmin()
                    || administrators.permissions(grant.get(), e.getId()).contains("grades.view");
            UUID current = TenantContext.id();
            Map<String, CurrentTenant> sisters = Objects.requireNonNull(transactions.execute(s -> {
                Establishment here = establishments.findById(current).orElseThrow();
                UUID groupId = here.getGroup() == null ? null : here.getGroup().getId();
                Map<String, CurrentTenant> found = new LinkedHashMap<>();
                establishments.findAll().stream().filter(Establishment::isActive).filter(e -> e.has(ModuleKey.ACADEMICS))
                        .filter(e -> e.getId().equals(current) || (groupId != null && e.getGroup() != null && groupId.equals(e.getGroup().getId())))
                        .filter(e -> e.getId().equals(current) || reachable.test(e))
                        .sorted(Comparator.comparing(Establishment::getName)).forEach(e -> found.put(e.getName(), tenants.of(e)));
                return found;
            }));
            sisters.forEach((name, t) -> rows.add(tenants.inside(t, () -> reports.compute(name, o))));
        }
        // levels in order of appearance: the first school's cycle sets the order, others add theirs after
        List<String> levels = new ArrayList<>();
        rows.forEach(r -> r.levels().forEach(l -> {
            if (!levels.contains(l.level())) levels.add(l.level());
        }));
        return new Report(labels[0], labels[1], labels[2], compositionsOnly, reports.passMark(), levels, rows);
    }

    static String slug(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}

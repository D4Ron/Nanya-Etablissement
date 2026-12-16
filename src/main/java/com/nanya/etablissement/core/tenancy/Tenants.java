package com.nanya.etablissement.core.tenancy;

import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.org.ModuleKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Runs work inside one establishment, in its own transaction: for public pages
 * (pre-registration, certificate check), payment webhooks and scheduled jobs.
 */
@Component
@RequiredArgsConstructor
public class Tenants {

    private final EstablishmentRepository establishments;
    private final TransactionTemplate transactions;

    /** Always a new transaction: the tenant is read when the session opens. */
    private TransactionTemplate fresh() {
        TransactionTemplate t = new TransactionTemplate(transactions.getTransactionManager());
        t.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return t;
    }

    public CurrentTenant of(Establishment e) {
        return new CurrentTenant(e.getId(), e.getSlug(), e.getCountry().getCode(), Set.copyOf(e.getModules()), Set.of());
    }

    public CurrentTenant byId(java.util.UUID id) {
        CurrentTenant tenant = fresh().execute(s -> establishments.findById(id).map(this::of).orElse(null));
        if (tenant == null) {
            throw new NotFoundException("Établissement introuvable");
        }
        return tenant;
    }

    public CurrentTenant bySlug(String slug, ModuleKey required) {
        CurrentTenant tenant = transactions.execute(s -> establishments.findBySlug(slug).filter(Establishment::isActive).map(this::of).orElse(null));
        if (tenant == null || (required != null && !tenant.has(required))) {
            throw new NotFoundException("Établissement introuvable");
        }
        return tenant;
    }

    public <T> T inside(CurrentTenant tenant, Supplier<T> work) {
        return TenantContext.run(tenant, () -> fresh().execute(s -> work.get()));
    }

    public void forEach(ModuleKey required, java.util.function.Consumer<CurrentTenant> work) {
        var all = transactions.execute(s -> establishments.findAll().stream().filter(Establishment::isActive)
                .filter(e -> required == null || e.has(required)).map(this::of).toList());
        all.forEach(t -> inside(t, () -> {
            work.accept(t);
            return null;
        }));
    }
}

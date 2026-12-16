package com.nanya.etablissement.core;

import com.nanya.etablissement.core.org.Campus;
import com.nanya.etablissement.core.org.CampusRepository;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.tenancy.CurrentTenant;
import com.nanya.etablissement.core.tenancy.TenantContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.nanya.etablissement.NanyaTest;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The database layer itself keeps establishments apart, even for code that forgets to. */
@NanyaTest
class TenantIsolationTest {

    @Autowired CampusRepository campuses;
    @Autowired EstablishmentRepository establishments;

    private CurrentTenant tenant(String slug) {
        var e = establishments.findBySlug(slug).orElseThrow();
        return new CurrentTenant(e.getId(), slug, "TG", Set.of(), Set.of());
    }

    @Test
    void withoutAnEstablishmentNothingIsVisibleOrSaved() {
        assertThat(campuses.findAll()).isEmpty();
        assertThatThrownBy(() -> campuses.save(new Campus("Orphelin", "Nulle part"))).isInstanceOf(Exception.class);
    }

    @Test
    void eachEstablishmentSeesOnlyItsOwnRowsAndFindByIdRespectsIt() {
        var tokoin = tenant("tokoin");
        var bujumbura = tenant("bujumbura");
        var rohero = TenantContext.run(bujumbura, () -> campuses.findAll().stream()
                .filter(c -> c.getName().equals("Campus Rohero")).findFirst().orElseThrow());

        assertThat(TenantContext.run(tokoin, () -> campuses.findAll()))
                .allSatisfy(c -> assertThat(c.getEstablishmentId()).isEqualTo(tokoin.id()));
        assertThat(TenantContext.run(tokoin, () -> campuses.findById(rohero.getId()))).isEmpty();

        // A row saved inside an establishment is stamped with it, whatever the code says.
        Campus saved = TenantContext.run(tokoin, () -> campuses.save(new Campus("Nouveau", "Lomé")));
        assertThat(saved.getEstablishmentId()).isEqualTo(tokoin.id());
    }

    @Test
    void systemJobsCanReadAcrossEstablishments() {
        assertThat(TenantContext.asRoot(() -> campuses.findAll()))
                .extracting(Campus::getName).contains("Campus principal", "Campus Rohero", "Campus Kinindo");
    }
}

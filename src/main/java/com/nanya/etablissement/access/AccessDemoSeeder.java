package com.nanya.etablissement.access;

import com.nanya.etablissement.access.AccessRepos.Badges;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.Tenants;
import com.nanya.etablissement.school.Repositories.Students;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Demo data: every enrolled pupil of the establishments that use badges gets one. */
@Component
@Order(15)
@ConditionalOnProperty(name = "nanya.seed.demo", havingValue = "true")
@RequiredArgsConstructor
public class AccessDemoSeeder implements ApplicationRunner {

    private final EstablishmentRepository establishments;
    private final Tenants tenants;
    private final Badges badges;
    private final Students students;
    private final AccessService access;

    @Override
    public void run(ApplicationArguments args) {
        establishments.findAll().stream().filter(e -> e.has(ModuleKey.ACCESS)).forEach(e -> tenants.inside(tenants.of(e), () -> {
            if (badges.count() == 0) {
                students.findAll().stream().filter(s -> access.currentEnrolment(s).isPresent()).forEach(s -> {
                    Badge b = new Badge();
                    b.setStudent(s);
                    b.setCode(AccessService.newCode());
                    b.setIssuedOn(LocalDate.now());
                    badges.save(b);
                });
            }
            return null;
        }));
    }
}

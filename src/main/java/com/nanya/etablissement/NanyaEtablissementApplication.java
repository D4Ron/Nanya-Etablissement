package com.nanya.etablissement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Nanya Établissement: school and university management, modular. The edition (nanya.edition)
 * decides which modules are installed; see docs/ARCHITECTURE.md.
 * Each top-level package under com.nanya.etablissement is a module.
 */
@SpringBootApplication
@EnableScheduling
@org.springframework.data.jpa.repository.config.EnableJpaRepositories(considerNestedRepositories = true)
public class NanyaEtablissementApplication {

    public static void main(String[] args) {
        SpringApplication.run(NanyaEtablissementApplication.class, args);
    }
}

package com.nanya.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Nanya Platform: Nanya Établissement and the NECE platforms on one modular backend.
 * Each top-level package under com.nanya.platform is a module; see docs/ARCHITECTURE.md.
 */
@SpringBootApplication
@EnableScheduling
@org.springframework.data.jpa.repository.config.EnableJpaRepositories(considerNestedRepositories = true)
public class NanyaPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(NanyaPlatformApplication.class, args);
    }
}

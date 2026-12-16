package com.nanya.etablissement;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.lang.annotation.*;

/**
 * Starts the application on its own in-memory database with the demo data.
 * The properties here outrank environment variables, so a machine-wide
 * SPRING_DATASOURCE_URL can never point the tests at a real database.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@SpringBootTest
@TestPropertySource(properties = {
        "spring.profiles.active=dev",
        "spring.datasource.url=jdbc:h2:mem:nanya-test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "nanya.seed.demo=true",
        "nanya.payments.sandbox=true",
        "nanya.messages.delay-ms=600000",
        "nanya.jwt.secret=dGVzdC1vbmx5LW5hbnlhLXBsYXRmb3JtLXNlY3JldC0zMi1ieXRlcy1sb25n"
})
public @interface NanyaTest {
}

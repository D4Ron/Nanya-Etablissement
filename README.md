# Nanya Platform

One modular backend for **Nanya Établissement** (school and university management) and the
four **NECE** platforms (Nanya School, Langues, Success, University). Establishments switch
on the modules they need. Architecture and module map: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

Spring Boot 4.2 (Java 17), Spring Security + JWT, JPA / Hibernate 7, Flyway, PostgreSQL
(H2 in development and tests).

## Run it

```powershell
./mvnw spring-boot:run
```

API on http://localhost:8080, documentation on http://localhost:8080/swagger-ui.html.
The `dev` profile uses an in-memory database with demo data: establishments `tokoin`
(school, Togo, XOF) and `bujumbura` (university, Burundi, BIF), accounts `*@nanya.test`,
password `password` (`admin@`, `direction@`, `secretariat@`, `comptabilite@`, `k.amouzou@`,
`parent@`, `direction.bujumbura@`, `academique.bujumbura@`).

> If your machine has a global `SPRING_DATASOURCE_URL` variable, it overrides these settings.
> Clear it in the terminal first (`$env:SPRING_DATASOURCE_URL = $null`). The tests are protected.

Production profile: `SPRING_PROFILES_ACTIVE=prod` with `DB_URL`, `DB_USERNAME`,
`DB_PASSWORD`, `JWT_SECRET` (32 bytes or more), `CORS_ORIGINS`.

## Calling the API

1. `POST /api/auth/login` with `{"identifier": "<e-mail or phone>", "password": "..."}` gives a token.
2. Send `Authorization: Bearer <token>` on every call.
3. `GET /api/me` lists the caller's establishments, roles, permissions and switched-on modules.
4. For establishment data, send `X-Establishment: <slug>`. The server checks the caller belongs
   there, applies their role's permissions, refuses modules that are off, and the database
   layer only ever returns that establishment's rows.

## Tests

```powershell
./mvnw test
```

They go through the HTTP API on the demo data: sign-in by e-mail or local phone number,
attempt limit, permissions per role and establishment, module switches enforced by the
server, temporary passwords, audit log without secrets, and separation of establishments
(a known id from another establishment is not found; nothing is saved without an establishment).

## Adding a module

1. A package `com.nanya.platform.<module>`.
2. Its entities extend `TenantOwned` when they belong to an establishment.
3. A `PermissionContributor` declares its permissions and the roles that get them.
4. Its controllers carry `@RequiresModule(ModuleKey.X)` and `@PreAuthorize("hasAuthority('...')")`.
5. Its tables come in a new Flyway migration `V<n>__<module>.sql`.
6. Mark entities `@Audited` when changes must be traced.

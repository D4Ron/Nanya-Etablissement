# Nanya Établissement

School and university management for groups of establishments in several countries
(Togo, Burundi): preschool to university, pupils and families, staff, timetables, roll call,
marks and report cards, LMD juries, fees, cash desk, bank slips, online payment, SMS.

One modular Spring Boot application: the API and the web application are served by the same
server. Each establishment switches on the modules it needs. Architecture:
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

| For | Document |
|---|---|
| Installing it on a VPS | [docs/Nanya-Etablissement-Installation.pdf](docs/Nanya-Etablissement-Installation.pdf) |
| Using it (direction, secretariat, teachers, families...) | [docs/Nanya-Etablissement-Manuel-utilisateur.pdf](docs/Nanya-Etablissement-Manuel-utilisateur.pdf) |
| Updating a server already installed (payment APIs, backup database) | [docs/Nanya-Etablissement-Mise-a-jour-deploiement.pdf](docs/Nanya-Etablissement-Mise-a-jour-deploiement.pdf) |
| What remains before parents can pay online (FedaPay, iHela, Dalapay) | [docs/Nanya-Etablissement-Paiements-a-faire.pdf](docs/Nanya-Etablissement-Paiements-a-faire.pdf) |
| Moving from the Laravel version | [docs/REPLACEMENT.md](docs/REPLACEMENT.md) |
| Trying it without installing anything | https://nanya-etablissement.vercel.app (static demo, fictitious data, `demo/`) |

The PDFs are generated: edit `docs/build-installation-pdf.py`, `docs/build-user-manual-pdf.py`,
`docs/build-paiements-pdf.py` or `docs/build-mise-a-jour-pdf.py`, then run it (`pip install reportlab`).

Spring Boot 4.2 (Java 17), Spring Security + JWT, JPA / Hibernate 7, Flyway, PostgreSQL 16
(H2 in development and tests). The web application (`web/`) is plain HTML, CSS and
JavaScript, with no build step; Maven copies it into the jar.

## Run it on a development machine

```powershell
.\dev.cmd
```

Opens on http://localhost:8080 (or `PORT`). `dev.cmd` runs the `dev` profile: an in-memory
database with demo data, the web application read straight from `web/` (reload the page
after an edit), Swagger on `/swagger-ui.html`. It also clears a machine-wide
`SPRING_DATASOURCE_URL`, which would otherwise override the database settings.

Demo establishments: `tokoin` (school, Togo, XOF) and `bujumbura` (university, Burundi,
BIF). Accounts `*@nanya.test`, password `password`: `admin@` (super administrator, attached to no establishment), `admin.finances@` (administrator attached to both establishments: finance and supervision),
`direction@`, `secretariat@`, `comptabilite@`, `k.amouzou@` (teacher), `parent@`,
`accueil@` (gate desk and parent: two roles, two spaces), `direction.bujumbura@`,
`academique.bujumbura@`. In `tokoin` every pupil has a badge, and the demo payments give
each fee colour: green, yellow (a fee due in four days) and red.

## Web application

`web/index.html` loads, in order: `js/ui.js` (helpers, French labels, screen registries),
`js/api.js` (calls, token, establishment header), `js/office.js` (staff: pupils, admissions,
structure, staff, accounts), `js/classroom.js` (programmes, timetables, roll call, marks,
report cards, teacher space), `js/finance.js` (including fee deadlines and colours),
`js/family.js` (parents and pupils), `js/access.js` (badges, scanners, gate desk),
`js/public.js` (online pre-registration, family sign-up), `js/app.js` (sign-in, menus
by permission and module, routing). Styles: `styles.css` (shared with the demo) and `app.css`.

A screen is a function in `V`, a button an entry in `ACT`, a menu item an entry in `OFFICE`
with the permission and module it needs. Menus only show what the caller's role allows; the
server checks again on every call.

## Calling the API

1. `POST /api/auth/login` with `{"identifier": "<e-mail or phone>", "password": "..."}` gives a token.
2. Send `Authorization: Bearer <token>` on every call.
3. `GET /api/me` lists the caller's establishments, roles, permissions and switched-on modules.
4. For establishment data, send `X-Establishment: <slug>`. The server checks the caller belongs
   there, applies their role's permissions, refuses modules that are off, and the database
   layer only ever returns that establishment's rows.

## Tests

```powershell
.\mvnw test
```

50 tests through the HTTP API on the demo data: sign-in by e-mail or phone, attempt limit,
permissions per role, module switches enforced by the server, editions, audit log without
secrets, separation of establishments; enrolment with a parent, roll call texting the family,
teacher scope, marks published to families only, report-card PDF, timetable clashes, desk,
bank-slip and online payments, arrears, university jury and transcript, online
pre-registration, family sign-up by SMS code, spreadsheet import, privacy export; fee
colours, waivers and reminders, badges refused at the gate when fees are late and blocking
is on, fixed scanners with their own key, people with several roles; super administrators and administrators limited to areas and establishments, without escalation; the end-of-year report; classroom entries sent again after a time offline
applied once, and a read-only (standby) database answered with a 503.

## Deploy

`Dockerfile` builds the application; `deploy/` runs it with PostgreSQL, a standby copy of the
database that follows it continuously and can take over (`deploy/promote-standby.sh`), Caddy
(HTTPS) and nightly backups copied off the server. Steps: the installation guide above.

## Adding a module

1. A package `com.nanya.etablissement.<module>`.
2. Its entities extend `TenantOwned` when they belong to an establishment.
3. A `PermissionContributor` declares its permissions and the roles that get them.
4. Its controllers carry `@RequiresModule(ModuleKey.X)` and `@PreAuthorize("hasAuthority('...')")`.
5. Its tables come in a new Flyway migration `V<n>__<module>.sql`.
6. Mark entities `@Audited` when changes must be traced.
7. Its screens go in `web/js`, with menu entries naming the permission and module.

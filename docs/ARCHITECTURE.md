# Nanya Établissement — architecture

Nanya Établissement manages a group of schools and universities in several countries. It was
first written in Laravel + Filament; this version is one modular Spring Boot application,
with the web application served by the same server.

## Principles

1. **One deployable application, cut into modules** (a modular monolith). One database, one
   sign-in, one deployment on the VPS. A module is a Java package under
   `com.nanya.etablissement.<module>`; modules talk to each other through public services,
   never through each other's tables.
2. **Modules are switched on per establishment.** A primary school runs *School
   administration + Academics + Finance*; a university adds *University*; a kindergarten adds
   *Preschool*. A request to a switched-off module is refused by the server, not only hidden
   in the interface (`@RequiresModule`).
3. **Data is separated by establishment by the database layer itself.** Every
   establishment-owned table has an `establishment_id`, filled and filtered automatically by
   Hibernate (`@TenantId`). A query cannot forget the filter.
4. **One account per person.** The same account can be a parent in one school and a teacher
   in another. What a person may do depends on their **membership** in an establishment
   (role), not on the account.
5. **Multi-country from the start.** Each establishment has a country, which gives its
   currency (XOF, BIF), phone prefix, time zone and the payment providers available there.
6. **Schema changes are versioned** (Flyway). Hibernate only validates.
7. **Ids are UUID v7**, so a local site server could later create rows offline and
   synchronise them.

## Modules

| Module | Package | What it covers |
|---|---|---|
| Core (always on) | `core` | establishments, groups, campuses; countries and currencies; accounts, memberships, roles, permissions; tenant isolation; audit log; notifications (SMS, in-app bell, announcements); files; group administrator bootstrap |
| School administration and learners (always on) | `school` | school years and periods, cycles, levels, classes, rooms; pupils, enrolment, matricules, guardians, authorised pick-up people, departures; admissions and online pre-registration; staff; spreadsheet import; privacy export and anonymisation |
| Academics | `academics` | subjects and programmes (coefficients, credits, hours), teacher assignments, timetable with clash checks, roll call, lesson log and homework, assessments and marks, publication to families, results, ranks, report cards, year decisions, teacher clock-in and hours |
| Finance | `finance` | fee schedules per level, invoices, payments and receipts, bank slips, bank-statement matching, arrears, daily report, online payment (FedaPay for XOF); fee standing (`FeeStanding`): green, yellow when a deadline is near, red when one has passed, with per-establishment rules, waivers and SMS reminders |
| University (LMD) | `university` | faculties and institutes, departments, programmes, teaching units and credits, semester juries with compensation, transcripts |
| Preschool | `academics` (skills) | skills record per period instead of marks |
| Badges and access control (off for a new establishment) | `access` | random badge codes (never the matricule), ID-1 cards with a QR code, gate desk scanning (keyboard-wedge scanner or camera), fixed scanners calling `POST /api/access/device/scan` with an `X-Device-Key` (stored as SHA-256), log of every scan. A red pupil is refused only when the establishment turned blocking on and no waiver runs; the answer never contains amounts |
| Portal | `portal` | dashboard, family space (children, marks, report cards, timetable, homework, absences, invoices, online payment) |

Module switches are stored per establishment (`establishment_modules`). Which modules exist
at all is decided by the installation (`Installation`, from `nanya.edition`,
`nanya.modules.add` and `nanya.modules.remove`). The installation used for Nanya Établissement
is `ETABLISSEMENT`: School, Academics, Finance, University, Preschool, Access.

The code also holds learning modules (`learning`, `tutor`, `commerce`, `nece`, `support`)
from the merge with a sister product. They belong to another edition, are switched off in
this one, answer 404 (`EditionFilter`) and have no screen in the web application.

## How a request is handled

```
HTTP request
  -> EditionFilter                paths of modules this installation does not have: 404
  -> JwtAuthenticationFilter      who is calling (account id in the token)
  -> TenantFilter                 which establishment (header X-Establishment: <slug>),
                                  checked against the caller's memberships
  -> ModuleGuard (@RequiresModule) is that module switched on for this establishment?
  -> @PreAuthorize                does the caller's role there allow it? ("students.manage"...)
  -> service / repository         Hibernate adds establishment_id to every query and insert
```

Paths outside `/api`, `/actuator` and `/v3` are the web application's static files.

## Web application

`web/` is a single-page application in plain JavaScript (no framework, no build), served
by Spring Boot from the jar (`classpath:/static`). Three shells: the office (staff), the
teacher space and the family space, plus public pages (pre-registration, application
tracking, family sign-up). Menus are built from the caller's permissions and the
establishment's modules (`GET /api/me`), so a role never sees a screen it may not use.
The design system (`styles.css`) is shared with the static demo in `demo/`.

The landing page (`home.js`, `home.css`) comes before sign-in; the demo uses the same two files.

It is installable and works offline. `sw.js` saves every file of the application on the first
visit. `web/js/offline.js` keeps the data in IndexedDB, per account: at sign-in, then every 15
minutes while the application is open and online (heavier parts once a day), it downloads what
the person's screens read; reads fall back to that copy, with a banner, when the network is down
or very slow, or the main database is down (502/503/504). Nothing refreshes while it is closed.
Roll call, marks, the lesson log, skills, teacher presence, applications and notifications read
are queued and replayed when the connection returns; each carries an `Idempotency-Key`, and
`IdempotencyFilter` keeps the first answer longer than a remembered session lasts, so a write
sent twice is applied once. Payments, enrolments, accounts and the gate are never queued.

"Stay signed in" gives a 30-day token (`SESSION_REMEMBER_DAYS`), renewed at most daily through
the `X-Session-Token` response header. Tokens carry the account's `session_version` (V13), which
a new password increments: that signs every other device out. A shared computer (box unticked)
gets a short token and keeps only the pages it opened.

## Backup database

`deploy/docker-compose.yml` runs `db-standby`, a PostgreSQL streaming replica of `db`
(replication slot, `deploy/standby/`). The application's JDBC URL lists both with
`targetServerType=preferPrimary`: while `db` is down it reads from the standby, and writes fail
with SQL state 25006, which `GlobalExceptionHandler` turns into a 503 (the web app then queues
classroom entries). Sign-in writes the login time, so new sign-ins wait for a primary.
`promote-standby.sh` stops `db`, promotes the standby and leaves a marker that keeps the old
`db` from starting again (no split brain); the installation guide (8.2) gives the way back.

## Roles

Establishment roles come from memberships: director, academic officer, head of department,
student affairs, secretary, HR officer, accountant, cashier, gatekeeper (scan desk only),
teacher, board member, quality officer, parent, student. One person can hold several roles in
the same establishment (one membership per role); their permissions are the union, and the web
application offers a switch between the spaces those roles open (office, teacher, family). Each module's `PermissionContributor` says which roles get which
permissions.

Above the establishment roles there are two administration levels (`core/admin`):

- **Super administrator** (`superAdmin` on the account): every permission in every
  establishment, present and future, attached to none (no membership). In the web app they
  sign in at group level (`App.atGroup`, no `X-Establishment`: group view, establishments,
  administrators) and open an establishment when they need one; the only one who creates establishments, switches modules and names or
  removes administrators and other super administrators. There is always at least one, and
  nobody removes their own rights. The first one is created at start-up from
  `NANYA_ADMIN_EMAIL` and `NANYA_ADMIN_PASSWORD` (`AdminBootstrap`).
- **Administrator** (`AdminGrant`): attached to exactly one establishment
  (`establishment_id`, V12), with areas (`AdminDomain`: administration, enrolment, academics, finance,
  access, read-only supervision), each a set of permissions. `TenantFilter` adds those
  permissions in that establishment, without any membership. An administrator
  cannot give themselves a role, cannot give a role whose permissions they do not hold, and
  nobody but a super administrator changes the roles or password of an administration
  account. Changes go to the audit log.

`GET /api/group/overview` (super administrators only) puts every establishment
side by side (dashboard figures, pupils late with fees).

## Needs gathered in the field

From needs interviews with establishments, on top of the brief:

| Need | Where it goes |
|---|---|
| Buy modules one by one, by budget | module switches per establishment |
| Two university tracks: faculties (licence, master, doctorate) and institutes (professional training) | `university`: programme track |
| Report cards follow a template imposed by the national authority | `academics`: report-card style per establishment |
| Results kept for good, long after the student leaves | marks and transcripts are never deleted; nightly backups copied off the server; export on request |
| Results soon after exams, parents notified with the mark and class statistics | publication of an assessment sends the SMS |
| Fees per programme, raised during the year, in instalments, no automatic exclusion of late payers | fee items added mid-year, arrears without blocking |
| Payment by bank deposit, slip brought to the office, checked against the bank | slips are claims until matched on the bank statement |
| A financial report every day | `finance`: daily report |
| Remote payment with automatic confirmation | online payment confirmed by the provider's webhook |
| Mostly part-time teachers, teacher presence | contract type, teacher clock-in and hours |
| Several campuses | `core`: campuses |
| Unstable internet; must keep working offline | the installed application works offline and synchronises; a local site server is not built (ids are already UUID v7) |

## Not built yet

Offline site server (a local server in the school); automatic failover (promotion is one
command, run by a person); e-mail sending (passwords are
reset by the direction); WhatsApp notifications; HR, payroll and accounting modules.

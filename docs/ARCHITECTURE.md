# Nanya Platform — architecture

One backend for **Nanya Établissement** and the four **NECE** platforms (Nanya School,
Langues, Success, University). It replaces three separate code bases that did the same
things several times:

| Existing code | What it brings | What happens to it |
|---|---|---|
| `nanya-etablissement` (Laravel + Filament) | school management for several establishments and countries, university rules, real SMS, online payment, imports, privacy | **rewritten here** as the core and the school-management modules |
| `XB19/Nanya-School` (Spring Boot + React) | course catalogue, lessons, exercises, auto-corrected assessments, progress, AI tutor; React interface | its learning code is **moved here** as the `learning` module; its React interface stays and calls this API |
| `XB19/NANYA` (NANYA Gestion, Spring Boot + React + Electron) | HR and payroll, SYSCOHADA accounting, treasury | payroll and accounting can become optional modules later; transport and cement sales stay in NANYA Gestion |

## Principles

1. **One deployable application, cut into modules** (a modular monolith). One database,
   one login, one deployment on the VPS. A module is a Java package under
   `com.nanya.platform.<module>`; modules talk to each other through public services
   and events, never through each other's tables.
2. **Modules are switched on per establishment.** A primary school can run *School
   administration + Academics + Finance*; a university adds *University*; a group can add
   *HR & payroll*. A request to a switched-off module is refused by the server, not only
   hidden in the interface (`@RequiresModule`).
3. **Data is separated by establishment by the database layer itself.** Every
   establishment-owned table has an `establishment_id`, filled and filtered automatically
   by Hibernate (`@TenantId`). A query cannot forget the filter.
4. **One account per person, across everything.** NECE requires a single account, a
   single learner profile and one progression history for its four platforms. The same
   account can also be a parent in one school, a teacher in another, and a student on
   Nanya University. What a person may do depends on their **membership** in an
   establishment (role), not on the account.
5. **Multi-country from the start.** Each establishment has a country, which gives its
   currency (XOF, BIF), phone prefix, time zone and the payment providers available there.
6. **Schema changes are versioned** (Flyway). Hibernate only validates.

## Modules

`core` is always on. The others are switched on per establishment
(`establishment_modules`), except the NECE products, which are switched on for the
platform and reached by any learner account.

| Module | Brief (superior's message) | Source |
|---|---|---|
| **core** | establishments, groups, campuses; countries, currencies; accounts, roles, permissions; tenant isolation; audit log; notifications (SMS, e-mail, in-app); files; imports/exports | Établissement + new |
| **school** (Établissement A, B, C) | school years, cycles (preschool → university), levels, classes, rooms; pupils, enrolment and re-enrolment, matricules, history, parents and guardians, authorised pick-up people; staff, qualifications, assignments, availability, teaching load | Établissement |
| **academics** (Établissement D) | subjects, curriculum, coefficients, UE and credits; timetable and room booking; lesson log; attendance; assessments, grades, averages, ranks; report cards and transcripts; decisions; semesters and juries (LMD); preschool skills | Établissement (+ Nanya-School roll call and teacher clock-in) |
| **finance** (Établissement E, NECE "paiements") | fee schedules per level and country, invoices, instalments, payments, balances and arrears, receipts, bank-statement reconciliation, Mobile Money (FedaPay for XOF; BIF provider to choose), financial reports | Établissement + Nanya-School (both had it) |
| **portal** (Établissement F) | admin, teacher, parent and student spaces; dashboards and statistics; documents and certificates | Établissement (API) + React interfaces |
| **learning** (shared engine of NECE) | catalogue, courses, lessons, resources, exercises, auto-corrected assessments, progress, learner profile, global progression history, content management | Nanya-School |
| **tutor** | AI tutor with guard-rails for minors, any provider | Nanya-School |
| **commerce** (NECE transversal) | catalogue of offers and prices, orders, subscriptions, access rights to content | new |
| **nece-school** | primary to lycée content on top of `learning`, parent space | Nanya-School |
| **nece-langues** | six national languages, vocabulary and grammar exercises, listening/reading, audio recording and playback, level tests, certificates. Pronunciation scoring by AI is R&D (see estimate) | new |
| **nece-success** | guidance, aptitude and psychometric tests, competitive exams, question bank, timed mock exams, revision plans, result analysis, profile-to-opportunity matching, candidate space | new |
| **nece-university** | programmes and tracks, enrolments and subscriptions, exams, certificates co-signed with partner universities, public verification (QR), freelance missions, partner-university space | new |
| **hr** (optional) | staff files, leave, payroll | NANYA Gestion |
| **accounting** (optional) | SYSCOHADA chart, journal, ledger, balance, automatic postings from finance and payroll | NANYA Gestion |

## What field visits require

From needs interviews with establishments (a Burundian university among them), on top of
the superior's brief:

| Need | Where it goes |
|---|---|
| Buy modules one by one, by budget, as a subscription | module switches per establishment now; establishment subscriptions and invoicing later in `commerce` |
| Two university tracks: faculties (licence, master, doctorate, open to those who passed the national exam) and institutes (professional training) | `university`: programme track |
| Report cards follow a template imposed by the national authority | `academics`: report-card templates per country |
| Results must be kept for good, long after the student leaves; past platforms lost them | grades and transcripts are never physically deleted; backups off-site; export on request |
| Results soon after exams, parents notified with the mark and statistics | `academics` + notifications |
| Fees per programme, raised during the year (internships), 3 instalments, no automatic exclusion of late payers | `finance`: fee items added mid-year, instalments, arrears without blocking |
| Payment by bank deposit only, slip brought to the office, checked against the bank | `finance`: slips are claims until matched on the bank statement |
| A financial report every day, not every quarter | `finance`: daily report |
| Remote payment with automatic confirmation | `finance`: online payment providers per country |
| Unstable internet; must keep working offline | a local server per site, synchronised with the cloud. Ids are UUID v7 from the start so both sides can create rows |
| Mostly part-time teachers (vacataires), teacher presence | `school`: contract type; `academics`: teacher clock-in |
| Several campuses, each with sections | `core`: campuses |
| Board, director general, academic service, HR, quality assurance, heads of department, student affairs | roles in `core` (configurable roles per establishment later) |
| Parents: many on WhatsApp, not all | notifications by SMS and WhatsApp |
| Support after delivery (chat or tickets), staff training | `support`: tickets from any establishment to the Nanya team |

## How a request is handled

```
HTTP request
  → JwtAuthenticationFilter       who is calling (account id in the token)
  → TenantFilter                  which establishment (header X-Establishment: <slug>),
                                  checked against the caller's memberships
  → ModuleGuard (@RequiresModule) is that module switched on for this establishment?
  → @PreAuthorize                 does the caller's role there allow it? ("students.create"...)
  → service / repository          Hibernate adds establishment_id to every query and insert
```

## Interfaces

- **Back-office (administration, secretariat, accounting, cashier)**: a React + TypeScript
  application on this API (replaces the Filament screens).
- **Learning, parents, pupils, teachers**: the existing Nanya-School React interface,
  re-pointed to this API.
- **Android**: the web interfaces are responsive; a packaged app (Capacitor or a PWA) can
  come later on the same API.

## Order of work

1. core (this commit): countries, groups, establishments, module switches, accounts,
   memberships and roles, JWT login by e-mail or phone, tenant isolation, audit log.
2. school + academics + finance: port of Établissement, with its tests.
3. learning + tutor: move Nanya-School's code onto the core (accounts, tenancy).
4. commerce, then the four NECE products on top of `learning`.
5. hr and accounting from NANYA Gestion, if schools ask for them.

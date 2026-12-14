# Nanya Établissement

School management for the Nanya group (NECE): preschool to university, several
establishments, several countries. Laravel 12 + Filament 5, French interface.

| Space | URL | For |
|---|---|---|
| Administration | `/admin/{establishment}` | direction, secretariat, accounting |
| Enseignants | `/enseignant/{establishment}` | teachers: roll call, grades, lesson log, timetable |
| Parents | `/parent` | families: one page per child (grades, absences, homework, payments) |
| Élèves | `/eleve` | pupils and students: day, homework, grades |

Each space is styled for its audience: dense for teachers, large and calm type for
parents, rounder and livelier for pupils.

## What is in it

**A. Organisation.** Group → establishments (each with a country: currency, phone
prefix, timezone) → campuses and rooms. Every record belongs to one establishment;
a global scope and a save guard make cross-establishment reads and writes impossible
(`app/Models/Concerns/BelongsToEstablishment.php`, `app/Support/Tenancy`).

**B. Pupils.** Records with automatic matricule (`NY-26-00042`), guardians shared
between siblings, authorised pick-up people, enrolment history, CSV export,
school certificate (PDF).

**C. Staff.** Accounts and roles per establishment (director, secretary,
accountant, cashier, teacher), teacher profiles with subjects and teaching load.

**D. Teaching.** Subjects and curriculum per level (coefficients, or LMD credits),
who teaches what, weekly timetable with clash detection (class, teacher, room),
lesson log and homework, roll call with immediate SMS to the family, assessments and
grade entry, publication to families, report cards (PDF) with weighted averages and
rank, end-of-year decisions, preschool skills follow-up.

**E. Finance.** Fee schedule per year and level, one invoice per enrolment,
instalments with due dates, payments (cash, Mobile Money, transfer, cheque) with
numbered receipts (PDF) and SMS, overdue tracking, collection dashboard.

**F. Admissions and audit.** Applications from submission to enrolment (the
accepted file becomes a pupil, re-using the guardian of an existing sibling), and a
read-only log of every change.

**G. University.** Faculties, departments and programmes; fees per programme with
instalments and the decision that fixed them; lecturers full-time or part-time; the
day's courses with lecturer presence; document checklist that must be complete before
enrolment. Adult students are contacted directly, not through their parents.

**H. Bank slips.** A slip brought by a student is only a claim. Accounting imports the
bank statement (CSV, see `docs/exemples/releve-bancaire.csv`) and only slips found there
with the same bank, reference and amount become payments; the rest are flagged. The
cashier role records slips but cannot confirm them. A monthly report lists what is
still unexplained.

## Run it locally

Requirements: PHP 8.3 with `intl`, `gd`, `pdo_sqlite`; Composer.

```bash
composer install
cp .env.example .env
php artisan key:generate
touch database/database.sqlite
php artisan migrate --seed       # demo data, about 30 s
php artisan serve
```

Open http://127.0.0.1:8000 and pick a space.

### Demo accounts (password `password`)

| Account | Sees |
|---|---|
| `admin@nanya.test` | every establishment (group super-admin) |
| `direction@nanya.test` | Tokoin, everything |
| `secretariat@nanya.test` | Tokoin, pupils, attendance, admissions |
| `comptabilite@nanya.test` | Tokoin, finance |
| `direction.bujumbura@nanya.test` | Bujumbura (university) |
| `comptabilite.bujumbura@nanya.test` | Bujumbura, finance and bank statements |
| `caisse.bujumbura@nanya.test` | Bujumbura, cashier |
| `k.amouzou@nanya.test` | teacher space, maths in four classes |
| `parent@nanya.test` | parent space, two children (3ème A and CE1 A) |
| `eleve@nanya.test` | pupil space, 3ème A |
| `etudiant@nanya.test` | student space, L3 Droit privé |

The demo is fictitious. The date it is tuned for is December 2026 (end of the first term).

**I. Going live.**
- **Lists from Excel.** Import pupils with their parents, or staff with their roles,
  from an .xlsx or .csv file (Administration → Importer des listes). Every line is
  checked before anything is saved, and siblings share one parent record.
- **Real SMS.** Every message is recorded (Vie scolaire → SMS envoyés) and sent
  through a queue with retries. The provider is chosen in `.env`: any HTTP gateway,
  or Twilio. E-mail is plain Laravel mail configuration.
- **Online payment.** Parents pay from their space through FedaPay (T-Money and
  Moov Money, XOF). The payment is booked only once FedaPay itself confirms it, and
  only once. Burundi stays at the cashier until a BIF provider is chosen.
- **Family access by SMS.** Parents and university students create their own
  account at `/acces-famille` with a code sent to the number on file, then sign in
  with that phone number.
- **Two-step sign-in.** Staff can set up an authenticator app; office staff are
  required to when `STAFF_MFA_REQUIRED=true`. Password reset by e-mail.
- **Report cards per country.** Each establishment chooses averages out of 20 with
  coefficients, or points and percentages, and sets the rank and the ministry heading.
- **Personal data.** A full export of what is held on a pupil, anonymisation once
  they have left, and a public privacy page (`/confidentialite`).

User guides per role, in French: `docs/guides`. Going to production: `docs/DEPLOYMENT.md`.

## Run it with Docker (PostgreSQL)

```bash
export APP_KEY=$(php artisan key:generate --show --no-ansi)   # or put APP_KEY in .env
docker compose up -d --build
docker compose exec app php artisan db:seed --force  # optional demo data
```

App on http://localhost:8080, caught e-mails on http://localhost:8025 (Mailpit).
The image runs migrations on start. A queue worker sends SMS and e-mails, and a
scheduler re-checks pending online payments. A database dump and an archive of the
uploaded files are written to `./backups` every 24 hours and kept 14 days; in
production they are also copied off the premises (`docker-compose.prod.yml`). To restore one:
`docker compose exec backup pg_restore -h db -U nanya -d nanya --clean --if-exists /backups/<file>`.

## Tests

```bash
php artisan test
```

They run on the demo seed and cover tenant isolation, permissions per role and
establishment, every back-office page, timetable clashes, averages and ranks,
publication rules, absence SMS, admissions, payments, audit log, PDFs and portal
isolation (a parent can never load another family's child).

## Where things are

| | |
|---|---|
| Back-office screens | `app/Filament/Resources`, `app/Filament/Pages`, `app/Filament/Widgets` |
| Teacher / parent / pupil spaces | `app/Filament/{Teacher,Parent,Student}`, `resources/views/portal` |
| Business rules | `app/Services` (grading, billing, admissions, documents, messaging) |
| Roles and permissions | `app/Support/Permissions/Access.php`, `app/Policies` |
| PDFs | `resources/views/pdf` (dompdf) |
| Demo data | `database/seeders` |

## Still to plug in

These need the school's own accounts and cannot be done from the code alone:

- **An SMS provider account** (sender name "NANYA" registered), then `SMS_*` in `.env`.
- **A FedaPay account** (sandbox first, then live after their verification), then
  `FEDAPAY_*` in `.env` and the webhook URL declared at FedaPay.
- **A Mobile Money / card provider for Burundi** (BIF): add a class behind
  `App\Services\Billing\MobileMoney\MobileMoneyProvider`.
- **An SMTP account** for e-mails, a domain name and a server, and an off-site
  storage for backups. See `docs/DEPLOYMENT.md`.
- **Report card templates**: the two layouts follow common practice in each country;
  compare them with an official bulletin from each establishment before the first term.

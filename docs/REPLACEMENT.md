# Retiring the old back-ends

`nanya-platform` now does what two separate back-ends did. This page says what replaces
what, what stays, and the order to switch over. Nothing is deleted from GitHub: the old
repositories stay as history until the switch is done.

## What replaces what

| Before | After |
|---|---|
| **Nanya Établissement** (Laravel 12 + Filament 5): models, migrations, policies, Filament resources, SMS, FedaPay, imports, PDF | The platform's `core`, `school`, `academics`, `university`, `finance` and `portal` packages. Every Filament screen has an API endpoint behind it; the screens themselves become a React back-office (to build). |
| **Nanya-School back-end** (Spring Boot): catalogue, lessons, exercises, assessments with teacher marking, progress, AI tutor, notifications, and its own school life (classes, timetable, attendance, grades, report cards, admissions, fees, parent space) | Learning and tutor: the platform's `learning` and `tutor` packages, extended for the four NECE products. School life: the platform's `school`, `academics`, `finance` and `portal` modules, which do the same with several establishments, countries and the university track. Notifications: `core/notify` (in-app bell plus SMS and WhatsApp). |
| **Nanya-School front-end** (React 19) | **Stays.** It is re-pointed to the platform API (see below). |
| Demo (static) | Moved into `nanya-platform/demo`, same Vercel project, now with the NECE learner space. |

What is not replaced: NANYA Gestion (transport and cement ERP). Its payroll and accounting
may become optional modules later.

## Re-pointing the Nanya-School front-end

The learning API keeps the same ideas (course, lesson, exercise, assessment, attempt,
progress, tutor conversation), so most screens only change URLs and a few field names:

| Nanya-School endpoint | Platform endpoint |
|---|---|
| `POST /api/auth/login`, `/register` | `POST /api/auth/login`, `POST /api/auth/signup/learner` (one account for all of NECE) |
| `GET /api/courses`, `/api/courses/{id}` | `GET /api/learning/{product}/courses` (product `SCHOOL`), `GET /api/learning/courses/{id}` |
| `GET /api/lessons/{id}` | `GET /api/learning/lessons/{id}`; solution: `GET /api/learning/exercises/{id}/solution` |
| progress endpoints | `POST /api/learning/lessons/{id}/progress`, `GET /api/learning/me/courses`, `GET /api/learning/me/history` |
| assessments and submissions | `POST /api/learning/quizzes/{id}/attempts`, then `POST /api/learning/attempts/{id}/submit` |
| teacher content screens | `/api/learning/authoring/...` (courses, lessons, exercises, resources, quizzes, questions, question bank) |
| `GET /api/submissions/pending`, `PATCH /api/submissions/{id}/grade` | `GET /api/learning/authoring/quizzes/{id}/to-grade`, `POST /api/learning/authoring/attempts/{id}/grade` (free answers: question type `OPEN`) |
| tutor | `/api/tutor/conversations`, `/api/tutor/conversations/{id}/messages` (unchanged) |
| `/api/notifications` (list, unread-count, read, read-all, delete, broadcast) | same paths; read and read-all are `POST`; broadcast takes `roles` and `X-Establishment` |
| `/api/users/me`, password | `GET /api/me`, `POST /api/me/password` |
| `/api/users/{parentId}/children/{childId}` | in a school: guardians on the pupil (`/api/school/students/{id}/guardians`); outside one: family links (`/api/family/links`, the child confirms with a code) |
| `/api/parent/...` (children, grades, report cards) | `/api/portal/children/...` (grades, attendance, timetable, homework, invoices, pay online); NECE progression: `/api/family/learners/{id}/history` |
| `/api/classes`, `/api/schedule-slots`, timetables | `/api/school/classes`, `/api/academics/timetable`, `/api/academics/classes/{id}/timetable`, `/api/academics/my-timetable` |
| `/api/attendance/...` (sheet, teacher clock-in, excuse) | `/api/academics/attendance`, `/api/academics/attendance/{id}/justify`, `/api/academics/lecture-checks` |
| `/api/grades`, `/api/report-cards/...` | `/api/academics/assessments` and `/grades` (marks published to families), `/api/academics/classes/{id}/results`, report-card PDF |
| `/api/admissions` (public form, desk, documents, admit) and `/track` | `/api/public/{school}/admissions` (form, then `GET /{reference}?contact=` to follow it), `/api/school/admissions` |
| `/api/finance/...` (fee schedules, payments, declare, validate, arrears, bank lines) | `/api/finance/fees`, invoices, `/payments`, `/slips` (bank deposits declared by families), `/bank-statements` (matching), online payment from `/api/portal` |
| new | offers and payment (`/api/public/offers`, `/api/commerce/orders`), certificates, Langues, Success, University, family links, support |

Every endpoint is described in Swagger (`/swagger-ui.html`). The main differences:

- Content is open when it is free, when the learner has a subscription to its product, or —
  for Nanya School — when the learner is a pupil of an establishment that has the
  *Contenus pédagogiques* module. The API answers 403 with a message to show otherwise.
- Questions come without the right answers; the correction comes back on submit, with a
  breakdown by topic.
- A school's own courses are written with the `X-Establishment` header and are visible only
  to its members; the public catalogue is written by NECE editors.
- Ids are UUIDs, not numbers; school data always needs the `X-Establishment` header.
- A quiz with free answers comes back with `awaitingGrading: true`; the learner gets a
  notification when the teacher has marked it.

## Order of the switch

1. **Agree with the Nanya-School author** on the API above, and on who builds what next
   (React back-office, re-pointing the learning front-end). Their repository gets a branch
   that works against this platform; nothing is pushed there without agreement.
2. Run the platform on the VPS next to the old Établissement app, on a copy of real data.
3. Import establishments, pupils, families and fees from the Laravel database (one-off
   script per table; ids are kept as UUIDs).
4. Switch one establishment at a time; keep the Laravel app read-only for a term.
5. Archive the old repositories once no establishment uses them.

## Local copies

On the developer machine, the Laravel code and the Nanya-School clone are removed once their
part is ported and passes the platform's tests; both remain on GitHub.

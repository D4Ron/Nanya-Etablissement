# From the Laravel version

Nanya Établissement was first written in Laravel 12 + Filament 5. This Spring Boot version
replaces it in the same repository: the Laravel commits are kept in the history (merge
commit "Merge the Laravel history of Nanya Établissement"), the Laravel files are gone from
the tree. To look at the old code: `git show <commit>:<path>`, or check out a commit from
before the merge.

## What replaces what

| Laravel version | This version |
|---|---|
| Models, migrations, policies, `BelongsToEstablishment` scope | JPA entities, Flyway migrations, `PermissionContributor`s, Hibernate `@TenantId` |
| Filament back-office at `/admin/{slug}` | the office in the web application, at `/` |
| Parent and student spaces at `/parent` | the family space in the web application, at `/` |
| `/acces-famille`, `/inscription/{slug}`, application tracking | `#/acces-famille`, `#/inscription/{slug}`, `#/inscription/{slug}/suivi` |
| Staff two-step sign-in, password reset by e-mail | password sign-in; the direction gives a temporary password (Comptes et rôles) |
| SMS drivers (`SMS_DRIVER` http / twilio) | one HTTP gateway (`NANYA_SMS_URL`, JSON + bearer token) |
| FedaPay | FedaPay, same webhook idea, at `/api/payments/webhooks/fedapay` |
| Excel import, PDF report cards and receipts, privacy export | same features, same columns for the import |
| `docker-compose.prod.yml`, `docs/DEPLOYMENT.md`, `docs/guides/*.md` | `deploy/`, the installation PDF, the user manual PDF |

## Moving a running installation

The database schema is new (UUID ids, other table names): there is no in-place upgrade.

1. Install this version on the server next to the old one (another domain or sub-domain).
2. Create the establishments, the school year and the structure, then import pupils and
   families with the spreadsheet import (export them from the old version first).
3. Re-enter the fee schedules and invoice the classes; enter balances already paid as
   payments with the reference of the old receipt.
4. Switch one establishment at a time; keep the old version read-only until the end of the term.
5. Keep a final backup of the old database: it holds the history of past years.

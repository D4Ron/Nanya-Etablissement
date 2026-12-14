# Going to production

One Linux server (2 vCPU, 4 GB RAM, 40 GB disk is plenty for several thousand
pupils) with Docker, a domain name pointing at it, and the accounts listed in
"What the school must provide". Everything else is in this repository.

## What the school must provide

| What | Why | Goes in `.env` |
|---|---|---|
| A domain, e.g. `ecole.example.tg`, with an A record to the server | HTTPS address of the app | `APP_DOMAIN` |
| An SMTP account (the school's mail host, or Brevo, Mailgun, SES...) | password reset, e-mails | `MAIL_*` |
| An SMS gateway account with the sender name "NANYA" registered | absences, receipts, sign-up codes | `SMS_*` |
| A FedaPay account (Togo, XOF) | online payment by parents | `FEDAPAY_*` |
| Off-site storage (S3-compatible bucket, Backblaze B2, SFTP...) | backups that survive the server | `RCLONE_CONFIG_OFFSITE_*` |

Secrets are only ever typed into `.env` on the server. Never commit them and never
send them by e-mail or WhatsApp.

## First installation

```bash
git clone https://github.com/D4Ron/Nanya-Etablissement.git && cd Nanya-Etablissement
cp .env.example .env
docker run --rm -v "$PWD":/app -w /app php:8.3-cli php -r "echo 'base64:'.base64_encode(random_bytes(32)).PHP_EOL;"
# put that value in APP_KEY, then fill APP_DOMAIN, DB_PASSWORD, MAIL_*, SMS_*, FEDAPAY_*, RCLONE_*
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

Then create the group administrator (do not load the demo data in production):

```bash
docker compose exec app php artisan tinker --execute="(new App\Models\User)->forceFill(['name' => 'Administrateur', 'email' => 'admin@example.tg', 'password' => 'CHANGE-ME', 'is_super_admin' => true])->save();"
```

They sign in at `https://<APP_DOMAIN>/admin`, change the password from their profile,
set up two-step sign-in (required), then create the establishments, school years,
classes, and import the staff and pupils (Administration → Importer des listes).

## What runs

| Service | Role |
|---|---|
| `caddy` | HTTPS on ports 80/443; gets and renews the certificate on its own |
| `app` | the application (runs the migrations on start) |
| `queue` | sends SMS and e-mails, retries on failure (5 tries over about 6 hours) |
| `scheduler` | re-checks online payments every 15 min, cleans expired codes |
| `db` | PostgreSQL 16 |
| `backup` | database dump + archive of uploaded files every 24 h in `./backups`, kept 14 days |
| `offsite` | copies `./backups` to the off-site storage every hour |

## SMS provider

Set `SMS_DRIVER=http` for most gateways (Togo and Burundi operators' business
APIs, aggregators). Describe the provider's API in `.env`:

```dotenv
SMS_HTTP_URL=https://api.provider.example/v1/sms/send
SMS_HTTP_TOKEN=...                       # sent as "Authorization: Bearer ..."
SMS_HTTP_FORMAT=json                     # or form
SMS_HTTP_FIELDS=to:to,message:text,sender:from   # our name:their name
SMS_HTTP_ID_PATH=data.id                 # where the message id is in their answer
SMS_HTTP_PLUS=true                       # false if they want 228... without "+"
```

`SMS_DRIVER=twilio` with `TWILIO_SID`, `TWILIO_TOKEN`, `TWILIO_FROM` also works.
Check the first messages in Vie scolaire → SMS envoyés: a failed message shows the
provider's error and can be sent again.

## Online payment (FedaPay)

1. Create the account, get the **sandbox** keys, set `FEDAPAY_ENVIRONMENT=sandbox`.
2. In the FedaPay dashboard, add a webhook to
   `https://<APP_DOMAIN>/paiement-en-ligne/webhook/fedapay` and copy its secret into
   `FEDAPAY_WEBHOOK_SECRET`.
3. Pay a test invoice from a parent account with FedaPay's test numbers, check the
   receipt and the SMS, then switch to the live keys and `FEDAPAY_ENVIRONMENT=live`.

The amount is booked only after the app asks FedaPay for the transaction's status;
the return page and the webhook cannot book anything by themselves. If the invoice
was paid at the cashier meanwhile, the online payment is marked "À vérifier" for
accounting instead of overpaying the invoice.

Only XOF is enabled. Burundi (BIF) parents keep paying at the cashier or by bank
slip until a provider is chosen there.

## Backups and restore

Check every week that new files appear in the off-site storage. Restore a database
dump:

```bash
docker compose exec backup pg_restore -h db -U nanya -d nanya --clean --if-exists /backups/nanya-YYYYMMDD-HHMM.dump
```

Restore the uploaded files:

```bash
docker compose run --rm -v nanya-etablissement_storage:/storage backup tar -xzf /backups/files-YYYYMMDD-HHMM.tar.gz -C /storage
```

Do a real restore on another machine once per term; an untested backup is a hope.

## Monitoring

- `https://<APP_DOMAIN>/up` answers 200 when the app and the database are up. Put it in a
  free uptime monitor (UptimeRobot, Better Stack) that alerts by SMS or e-mail.
- `docker compose ps` must show every service "healthy".
- Errors: `docker compose logs --since 24h app queue | grep -i error`.
- Failed SMS: Vie scolaire → SMS envoyés, filter "Échec".
- Online payments to check: status "À vérifier" in the database table
  `online_payments` (accounting is told by the parent).

## Updates

```bash
git pull
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

Migrations run on start. Take a manual dump first for big updates
(`docker compose exec backup pg_dump -h db -U nanya -d nanya -Fc -f /backups/before-update.dump`).

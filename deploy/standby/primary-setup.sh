#!/bin/sh
# Main database: lets the standby copy it continuously (streaming replication).
# Runs by itself the first time the database is created (docker-entrypoint-initdb.d).
# On a server installed before the standby existed, run it once by hand:
#   docker compose exec db sh /standby/primary-setup.sh
set -eu
: "${REPLICATION_PASSWORD:?Set REPLICATION_PASSWORD in .env (letters and digits only)}"
case "$REPLICATION_PASSWORD" in *[!A-Za-z0-9]*) echo "REPLICATION_PASSWORD: letters and digits only" >&2; exit 1;; esac
DB_USER="${POSTGRES_USER:-nanya}"
DB_NAME="${POSTGRES_DB:-nanya}"
DATA="${PGDATA:-/var/lib/postgresql/data}"

psql -v ON_ERROR_STOP=1 -U "$DB_USER" -d "$DB_NAME" <<SQL
DO \$\$
BEGIN
  IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'replicator') THEN
    ALTER ROLE replicator WITH REPLICATION LOGIN PASSWORD '$REPLICATION_PASSWORD';
  ELSE
    CREATE ROLE replicator WITH REPLICATION LOGIN PASSWORD '$REPLICATION_PASSWORD';
  END IF;
END
\$\$;
SQL

if ! grep -q '^host replication replicator' "$DATA/pg_hba.conf"; then
  echo 'host replication replicator all scram-sha-256' >> "$DATA/pg_hba.conf"
fi
psql -U "$DB_USER" -d "$DB_NAME" -c 'SELECT pg_reload_conf();' >/dev/null
echo "primary-setup: replication allowed for the standby"

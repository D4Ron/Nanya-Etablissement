#!/bin/sh
# Standby database: on its first start, copies the main database, then follows it continuously
# and answers read-only. Promoted with deploy/promote-standby.sh if the main database is lost.
set -eu
: "${PRIMARY_HOST:?}"
: "${REPLICATION_PASSWORD:?Set REPLICATION_PASSWORD in .env}"
DATA="${PGDATA:-/var/lib/postgresql/data}"

if [ ! -s "$DATA/PG_VERSION" ]; then
  echo "standby: waiting for the main database ($PRIMARY_HOST)..."
  until pg_isready -h "$PRIMARY_HOST" -p 5432 -q; do sleep 3; done
  echo "standby: first copy of the main database..."
  mkdir -p "$DATA"
  chown postgres:postgres "$DATA"
  chmod 700 "$DATA"
  # -R writes standby.signal and the connection to the main database; the slot keeps the
  # changes the standby has not received yet (bounded by max_slot_wal_keep_size on the main one).
  su-exec postgres env PGPASSWORD="$REPLICATION_PASSWORD" pg_basebackup \
    -h "$PRIMARY_HOST" -U replicator -D "$DATA" -R -X stream -C -S nanya_standby -P
  echo "standby: copy done, now following the main database"
fi
exec docker-entrypoint.sh postgres -c hot_standby=on

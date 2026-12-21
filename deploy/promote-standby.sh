#!/bin/sh
# The main database is lost (disk, corruption...): the standby becomes the main database.
# From the deploy folder:   sh promote-standby.sh
# The application finds it by itself (DB_URL lists both); writes work again within a minute.
# The old "db" is then kept from starting (standby/state/promoted): two main databases would
# each get different data. Rebuild it as the new standby: docs, chapitre « Base de secours ».
set -eu
cd "$(dirname "$0")"
old="$(docker compose ps -q db 2>/dev/null || true)"
if [ -n "$old" ]; then
  echo "Stopping the old main database..."
  docker stop "$old" >/dev/null || true      # only this container: the standby and the app keep running
fi
mkdir -p standby/state
date '+%Y-%m-%d %H:%M' > standby/state/promoted
echo "Promoting the standby..."
docker compose exec -T db-standby psql -U nanya -d nanya -c "SELECT pg_promote(wait => true);" >/dev/null
docker compose exec -T db-standby psql -U nanya -d nanya -tAc \
  "SELECT CASE WHEN pg_is_in_recovery() THEN 'ECHEC : toujours en lecture seule' ELSE 'OK : la base de secours est maintenant la base principale' END;"
echo "The application reconnects by itself within a minute (or now: docker compose restart app)."

#!/bin/sh
# Main database start. Once the standby has been promoted (promote-standby.sh), this old main
# database must never accept writes again: two main databases would each get different data.
# It stays stopped until it is rebuilt as the new standby (docs: chapitre base de secours).
if [ -e /standby-state/promoted ]; then
  echo "db: the standby became the main database on $(cat /standby-state/promoted). This old database does not start." >&2
  echo "db: rebuild it as the new standby (docs), then delete deploy/standby/state/promoted." >&2
  sleep 3600
  exit 1
fi
exec docker-entrypoint.sh "$@"

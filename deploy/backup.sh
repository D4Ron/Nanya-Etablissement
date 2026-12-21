#!/bin/sh
# Runs in the "backup" service. Once a day at BACKUP_HOUR (UTC): database dump + uploaded files.
# "sh /backup.sh now" takes one backup straight away (before an update, for instance).
set -u
mkdir -p /backups

backup() {
  stamp=$(date -u +%Y%m%d-%H%M)
  if pg_dump -h db,db-standby -U nanya -d nanya -Fc -f "/backups/nanya-$stamp.dump"; then
    echo "backup: database ok ($stamp)"
  else
    rm -f "/backups/nanya-$stamp.dump"
    echo "BACKUP FAILED: database ($stamp)" >&2
  fi
  if tar -czf "/backups/files-$stamp.tar.gz" -C /uploads .; then
    echo "backup: files ok ($stamp)"
  else
    echo "BACKUP FAILED: files ($stamp)" >&2
  fi
  # Older than KEEP_DAYS: removed here (the off-site copy keeps its own history).
  find /backups -name 'nanya-*.dump' -mtime +"$KEEP_DAYS" -delete
  find /backups -name 'files-*.tar.gz' -mtime +"$KEEP_DAYS" -delete
}

if [ "${1:-}" = "now" ]; then
  backup
  exit 0
fi

last=""
while true; do
  today=$(date -u +%Y%m%d)
  if [ "$(date -u +%H)" -ge "$BACKUP_HOUR" ] && [ "$last" != "$today" ]; then
    backup
    last=$today
  fi
  sleep 300
done

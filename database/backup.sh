#!/usr/bin/env bash
# Makes a compressed backup of the Brew POS database and keeps only the newest ones.
#
#   DB_PASSWORD='...' ./database/backup.sh
#
# Settings (environment variables, all optional): PGHOST (localhost) PGPORT (5432) DB_NAME (brewpos)
# DB_USER (brewpos) DB_PASSWORD  BACKUP_DIR (<project>/backups)  KEEP (30 = number of backups to keep)
#
# Every night at 03:30 (add with `crontab -e`):
#   30 3 * * *  DB_PASSWORD='...' /path/to/brew-pos/database/backup.sh >> /path/to/backup.log 2>&1
#
# A backup that stays on the same computer does not protect against that computer failing:
# copy the backups folder to a USB drive or cloud storage as well.

set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(dirname "$HERE")"
PGHOST="${PGHOST:-localhost}"
PGPORT="${PGPORT:-5432}"
DB_NAME="${DB_NAME:-brewpos}"
DB_USER="${DB_USER:-brewpos}"
BACKUP_DIR="${BACKUP_DIR:-$ROOT/backups}"
KEEP="${KEEP:-30}"

[[ "$KEEP" =~ ^[0-9]+$ ]] && [ "$KEEP" -ge 1 ] || { echo "ERROR: KEEP must be a number of 1 or more" >&2; exit 1; }
command -v pg_dump >/dev/null 2>&1 || { echo "ERROR: pg_dump not found (install the PostgreSQL client tools)" >&2; exit 1; }
[ -n "${DB_PASSWORD:-}" ] && export PGPASSWORD="$DB_PASSWORD"

mkdir -p "$BACKUP_DIR"
FILE="$BACKUP_DIR/$DB_NAME-$(date +%Y%m%d-%H%M%S).dump"
TMP="$FILE.partial"

# Write to a temporary name first so a failed backup never looks like a good one.
trap 'rm -f "$TMP"' EXIT
pg_dump -h "$PGHOST" -p "$PGPORT" -U "$DB_USER" -Fc -f "$TMP" "$DB_NAME"
mv "$TMP" "$FILE"
trap - EXIT
echo "Backup written: $FILE ($(du -h "$FILE" | cut -f1))"

# Keep the newest $KEEP backups, delete older ones.
i=0
while IFS= read -r old; do
  i=$((i + 1))
  if [ "$i" -gt "$KEEP" ]; then rm -f -- "$old"; echo "Removed old backup: $old"; fi
done < <(ls -1t "$BACKUP_DIR"/"$DB_NAME"-*.dump 2>/dev/null || true)

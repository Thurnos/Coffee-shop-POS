#!/usr/bin/env bash
# Restores a backup made by backup.sh. THIS REPLACES everything currently in the database.
#
#   1. Stop the Brew POS application first.
#   2. DB_PASSWORD='...' ./database/restore.sh backups/brewpos-20261121-033000.dump
#   3. Start the application again.
#
# Add --yes to skip the confirmation question (for scripts).
# Settings (environment variables, all optional): PGHOST PGPORT DB_NAME DB_USER DB_PASSWORD

set -euo pipefail

PGHOST="${PGHOST:-localhost}"
PGPORT="${PGPORT:-5432}"
DB_NAME="${DB_NAME:-brewpos}"
DB_USER="${DB_USER:-brewpos}"

FILE=""
ASSUME_YES="no"
for arg in "$@"; do
  case "$arg" in
    --yes) ASSUME_YES="yes" ;;
    -h|--help) sed -n '2,10p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    -*) echo "Unknown option: $arg" >&2; exit 2 ;;
    *) FILE="$arg" ;;
  esac
done

[ -n "$FILE" ] || { echo "Usage: $0 [--yes] <backup-file.dump>" >&2; exit 2; }
[ -f "$FILE" ] || { echo "ERROR: file not found: $FILE" >&2; exit 1; }
command -v pg_restore >/dev/null 2>&1 || { echo "ERROR: pg_restore not found (install the PostgreSQL client tools)" >&2; exit 1; }
[ -n "${DB_PASSWORD:-}" ] && export PGPASSWORD="$DB_PASSWORD"

# Refuse files that are not PostgreSQL custom-format dumps, before anything is deleted.
pg_restore --list "$FILE" >/dev/null 2>&1 || { echo "ERROR: $FILE is not a valid backup file" >&2; exit 1; }

if [ "$ASSUME_YES" != "yes" ]; then
  echo "This will REPLACE all data in database '$DB_NAME' on $PGHOST:$PGPORT with the contents of:"
  echo "    $FILE"
  read -r -p "Type the database name ($DB_NAME) to continue: " answer
  [ "$answer" = "$DB_NAME" ] || { echo "Cancelled."; exit 1; }
fi

pg_restore -h "$PGHOST" -p "$PGPORT" -U "$DB_USER" -d "$DB_NAME" \
  --clean --if-exists --no-owner --exit-on-error --single-transaction "$FILE"
echo "Restored from $FILE"

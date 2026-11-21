#!/usr/bin/env bash
# Builds the Brew POS PostgreSQL database from nothing:
#   1. creates the login (role) and the empty database      (needs a PostgreSQL superuser, once)
#   2. creates all tables and the starter menu               (the application's own Flyway migrations)
#   3. checks that everything is there
#
# Usage:
#   DB_PASSWORD='choose-a-password' ./database/build-database.sh            # normal: Maven runs the migrations
#   DB_PASSWORD='choose-a-password' ./database/build-database.sh --sql-only # no Java/Maven needed: psql runs the .sql files
#
# Settings (environment variables, all optional except DB_PASSWORD):
#   PGHOST (localhost)  PGPORT (5432)  PGSUPERUSER (postgres)  PGPASSWORD (superuser password, if it has one)
#   DB_NAME (brewpos)   DB_USER (brewpos)   DB_PASSWORD (password for the application's login)
#
# Safe to run again: an existing login/database is kept, and in --sql-only mode a database that already
# has tables is left alone. Works on Linux, macOS, WSL and Git Bash for Windows.

set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(dirname "$HERE")"
MIGRATIONS="$ROOT/src/main/resources/db/migration"

PGHOST="${PGHOST:-localhost}"
PGPORT="${PGPORT:-5432}"
SUPERUSER="${PGSUPERUSER:-postgres}"
DB_NAME="${DB_NAME:-brewpos}"
DB_USER="${DB_USER:-brewpos}"
MODE="app"

usage() { sed -n '2,19p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; }

for arg in "$@"; do
  case "$arg" in
    --sql-only) MODE="sql" ;;
    -h|--help)  usage; exit 0 ;;
    *) echo "Unknown option: $arg" >&2; usage >&2; exit 2 ;;
  esac
done

die() { echo "ERROR: $*" >&2; exit 1; }
say() { echo "==> $*"; }

command -v psql >/dev/null 2>&1 || die "psql not found. Install the PostgreSQL client tools first."

# The names are placed inside quotes in SQL, so only plain lower-case names are accepted.
[[ "$DB_NAME" =~ ^[a-z_][a-z0-9_]*$ ]] || die "DB_NAME must be lower-case letters, digits and underscores (got '$DB_NAME')"
[[ "$DB_USER" =~ ^[a-z_][a-z0-9_]*$ ]] || die "DB_USER must be lower-case letters, digits and underscores (got '$DB_USER')"

GENERATED_PASSWORD=""
if [ -z "${DB_PASSWORD:-}" ]; then
  if command -v openssl >/dev/null 2>&1; then
    DB_PASSWORD="$(openssl rand -hex 16)"
  else
    DB_PASSWORD="$(LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 32 || true)"
  fi
  GENERATED_PASSWORD="$DB_PASSWORD"
fi

admin_psql() { psql -h "$PGHOST" -p "$PGPORT" -U "$SUPERUSER" -v ON_ERROR_STOP=1 -X "$@"; }
app_psql()   { PGPASSWORD="$DB_PASSWORD" psql -h "$PGHOST" -p "$PGPORT" -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -X "$@"; }

# ---------------------------------------------------------------- 1. login and database
say "Connecting to PostgreSQL at $PGHOST:$PGPORT as '$SUPERUSER'"
admin_psql -d postgres -Atc "SELECT 1" >/dev/null \
  || die "Cannot connect. Check PGHOST/PGPORT/PGSUPERUSER, and set PGPASSWORD if the superuser has a password."

if [ -z "$(admin_psql -d postgres -Atc "SELECT 1 FROM pg_roles WHERE rolname = '$DB_USER'")" ]; then
  say "Creating login '$DB_USER'"
  admin_psql -d postgres -v pw="$DB_PASSWORD" <<SQL
CREATE ROLE "$DB_USER" LOGIN PASSWORD :'pw';
SQL
else
  say "Login '$DB_USER' already exists (its password is left unchanged)"
  GENERATED_PASSWORD=""
fi

if [ -z "$(admin_psql -d postgres -Atc "SELECT 1 FROM pg_database WHERE datname = '$DB_NAME'")" ]; then
  say "Creating database '$DB_NAME'"
  admin_psql -d postgres -c "CREATE DATABASE \"$DB_NAME\" OWNER \"$DB_USER\" ENCODING 'UTF8' TEMPLATE template0"
else
  say "Database '$DB_NAME' already exists"
fi

# ---------------------------------------------------------------- 2. tables and starter data
if [ "$MODE" = "sql" ]; then
  if [ "$(app_psql -Atc "SELECT to_regclass('public.menu_item') IS NOT NULL")" = "t" ]; then
    say "The database already has tables; leaving them untouched"
  else
    LAST=""
    for f in $(ls "$MIGRATIONS"/V*.sql | sort -V); do
      say "Applying $(basename "$f")"
      app_psql --single-transaction -q -f "$f"
      LAST="$f"
    done
    LAST_VERSION="$(basename "$LAST" | sed -E 's/^V([0-9]+)__.*/\1/')"
    cat <<MSG

NOTE: the tables were built directly with psql, so the application does not know they exist yet.
Start the application ONCE with these two settings so it records this version and only applies future changes:
    SPRING_FLYWAY_BASELINE_ON_MIGRATE=true SPRING_FLYWAY_BASELINE_VERSION=$LAST_VERSION
MSG
  fi
else
  command -v mvn >/dev/null 2>&1 || die "Maven (mvn) not found. Install it, or run this script with --sql-only."
  say "Running the application's migrations (this downloads dependencies the first time)"
  export DB_URL="jdbc:postgresql://$PGHOST:$PGPORT/$DB_NAME" DB_USER DB_PASSWORD
  ( cd "$ROOT" && mvn -DskipTests spring-boot:run \
      -Dspring-boot.run.profiles=postgres \
      -Dspring-boot.run.arguments="--brew.migrate-only=true --server.port=0" )
fi

# ---------------------------------------------------------------- 3. check
say "Checking the result"
app_psql -f "$HERE/verify.sql"

cat <<MSG

Database ready:  jdbc:postgresql://$PGHOST:$PGPORT/$DB_NAME   (login '$DB_USER')
Run the application against it with:
    export DB_PASSWORD='<the password>'$( [ "$PGHOST:$PGPORT/$DB_NAME/$DB_USER" != "localhost:5432/brewpos/brewpos" ] && echo " DB_URL='jdbc:postgresql://$PGHOST:$PGPORT/$DB_NAME' DB_USER='$DB_USER'" )
    mvn spring-boot:run -Dspring-boot.run.profiles=postgres
MSG
if [ -n "$GENERATED_PASSWORD" ]; then
  echo
  echo "A password was generated for '$DB_USER' because DB_PASSWORD was not set. It is shown ONLY now:"
  echo "    $GENERATED_PASSWORD"
fi

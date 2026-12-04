#!/usr/bin/env bash
# Creates the database (if missing) and the application role conphinity_app, with its password
# taken from the environment. Run once per environment, as a PostgreSQL superuser, before the
# first application start. Flyway runs the migrations on that first start.
set -euo pipefail

: "${DB_APP_PASSWORD:?Set DB_APP_PASSWORD. It is read from the environment and never stored in a file.}"
export PGHOST="${PGHOST:-localhost}"
export PGPORT="${PGPORT:-5432}"
export PGUSER="${PGUSER:-postgres}"
DB_NAME="${PGDATABASE:-conphinity}"
HERE="$(cd "$(dirname "$0")" && pwd)"

if ! psql -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '${DB_NAME}'" | grep -q 1; then
  psql -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE ${DB_NAME}"
  echo "Created database ${DB_NAME}"
fi

psql -d "${DB_NAME}" -v ON_ERROR_STOP=1 -v app_password="${DB_APP_PASSWORD}" \
     -f "${HERE}/../db/bootstrap/create_app_role.sql"
echo "Role conphinity_app is ready. Start the application to run Flyway migrations V1 to V6."

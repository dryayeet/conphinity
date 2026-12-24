#!/usr/bin/env bash
# Fills the separate conphinity_demo database with demo customers and three months of history.
# Run it after the app has started once against that database, so the tables exist. See DEMO.md.
# Connects as a superuser (PGUSER defaults to postgres). Refuses to run on a database with users.
set -euo pipefail

export PGHOST="${PGHOST:-localhost}"
export PGPORT="${PGPORT:-5432}"
export PGUSER="${PGUSER:-postgres}"
export PGDATABASE=conphinity_demo

if [ "$(psql -tAc "SELECT to_regclass('public.users') IS NOT NULL")" != "t" ]; then
  echo "conphinity_demo has no tables yet. Start the app against it once, then run this again." >&2
  exit 1
fi

# Every demo login uses this password. It is prompted for when not already set, and only its hash is stored.
if [ -z "${DEMO_PASSWORD:-}" ]; then
  read -r -s -p "Password for the demo logins (12-72 characters): " DEMO_PASSWORD
  echo
fi
if [ "${#DEMO_PASSWORD}" -lt 12 ] || [ "${#DEMO_PASSWORD}" -gt 72 ]; then
  echo "The demo password must be 12 to 72 characters" >&2
  exit 1
fi
export DEMO_PASSWORD

psql -q -v ON_ERROR_STOP=1 -f "$(cd "$(dirname "$0")" && pwd)/seed-demo.sql"
echo "Demo data is ready. Logins: admin, asha, rohan, meera, kabir (each @demo.test)."

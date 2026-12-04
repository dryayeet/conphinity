#!/usr/bin/env bash
# Creates one ADMIN user through the admin-provision profile, which starts no web server and exits.
# The password is prompted for when not already set, so it stays out of shell history.
# Requires the same environment as the application: DB_APP_PASSWORD, FLYWAY_USER, FLYWAY_PASSWORD, JWT_SECRET.
# Exit codes: 0 created, 2 input or policy problem, 1 unexpected failure.
set -euo pipefail

: "${PROVISION_ADMIN_EMAIL:?Set PROVISION_ADMIN_EMAIL}"
: "${DB_APP_PASSWORD:?Set DB_APP_PASSWORD}"
: "${FLYWAY_USER:?Set FLYWAY_USER}"
: "${FLYWAY_PASSWORD:?Set FLYWAY_PASSWORD}"
: "${JWT_SECRET:?Set JWT_SECRET (base64, at least 32 bytes)}"

if [ -z "${PROVISION_ADMIN_PASSWORD:-}" ]; then
  read -r -s -p "Admin password (12-72 characters): " PROVISION_ADMIN_PASSWORD
  echo
  export PROVISION_ADMIN_PASSWORD
fi

cd "$(dirname "$0")/.."
mvn -q -DskipTests spring-boot:run -Dspring-boot.run.profiles=admin-provision

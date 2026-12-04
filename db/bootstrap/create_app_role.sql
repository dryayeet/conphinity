-- ============================================================================
-- Conphinity - One-time bootstrap of the application database role.
-- Run as a superuser/DBA BEFORE Flyway. V2 and V3 GRANT to conphinity_app,
-- so the role must exist first. Lives outside db/migration so Flyway ignores it.
--
-- Idempotent: creates the role if missing, and resets its password on every
-- run (so rerunning this file also rotates the password).
--
-- Usage (password comes from the environment, never from this file):
--   psql -v ON_ERROR_STOP=1 -v app_password="$DB_APP_PASSWORD" -f create_app_role.sql
-- Note: -v puts the value in the process list briefly; run from a trusted host.
-- ============================================================================

SELECT 'CREATE ROLE conphinity_app LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'conphinity_app')
\gexec

SELECT format('ALTER ROLE conphinity_app WITH LOGIN PASSWORD %L', :'app_password')
\gexec

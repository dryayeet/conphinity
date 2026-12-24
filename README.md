# Conphinity Core Banking

Spring Boot 3.4.5 (Java 21) backend, PostgreSQL 16, Angular 19 frontend.

How it works and why: [ARCHITECTURE.md](ARCHITECTURE.md).

## Layout
- `src/main/java/com/conphinity/bank/` backend (config, security, model, dto, repository, service, job, controller, exception)
- `src/main/resources/db/migration/` Flyway V1 to V6
- `db/bootstrap/create_app_role.sql` creates the app's database role. Runs before Flyway, outside the migrations
- `src/test/java/` unit tests and Testcontainers integration tests
- `frontend/` Angular app (karma tests in `src/app/**/*.spec.ts`)
- `deploy/nginx/` production reverse proxy
- `scripts/` `bootstrap-db.sh` and `provision-admin.sh`

## Quick start
Needs Java 21, Maven 3.9+, Node 20+, and PostgreSQL 16 with `psql` on the PATH. On Windows, run the scripts in Git Bash.

1. Start PostgreSQL. Create the database and the `conphinity_app` role, as a superuser (`PGUSER` defaults to `postgres`):
   `DB_APP_PASSWORD=<choose one> bash scripts/bootstrap-db.sh`
2. Export the settings the app reads:
   - `DB_APP_PASSWORD`: the password from step 1
   - `FLYWAY_USER`, `FLYWAY_PASSWORD`: the role that runs migrations. Locally this can be `postgres`. In production, use a
     dedicated role that owns the database: `ALTER DATABASE conphinity OWNER TO <role>`
   - `JWT_SECRET`: `openssl rand -base64 32`
   - Optional: `DB_URL` (default `jdbc:postgresql://localhost:5432/conphinity`), `CORS_ALLOWED_ORIGINS` (default `http://localhost:4200`)
3. `mvn spring-boot:run` (Flyway creates the tables on the first start)
4. `PROVISION_ADMIN_EMAIL=<email> bash scripts/provision-admin.sh` creates an admin
5. `cd frontend && npm install && npm start`, then open http://localhost:4200

## Tests
- `mvn -B clean verify` (the integration tests need Docker)
- `cd frontend && npm test` (needs Chrome)

## Where the code differs from the master document
- Interest runs at 00:05 IST on the 1st for the previous month, on the month-end balance. Only months that have ended can be run.
- The interest run response also has `accountsFailed`. The monthly report groups by billing month, not posting date.
- Transfers take `destinationAccountNumber`, not `destinationAccountId`.
- A locked login returns the same 401 as a wrong password.
- Accounts open with a zero balance. `initialDeposit` is not supported.

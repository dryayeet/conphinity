# Conphinity Core Banking

Spring Boot 3.4.5 (Java 21) backend, PostgreSQL 16, Angular 19 frontend.

How it works and why: [ARCHITECTURE.md](ARCHITECTURE.md). Demo data and run order: [DEMO.md](DEMO.md).

## Screenshots
The names and accounts are demo data.

| Dashboard | Transfer |
|---|---|
| ![Customer dashboard with account cards](docs/screenshots/dashboard.png) | ![Transfer form](docs/screenshots/transfer.png) |

| Statement for one month | Payment with a lost reply |
|---|---|
| ![Statement with running balance](docs/screenshots/statement.png) | ![Card offering a safe retry of an unconfirmed payment](docs/screenshots/unconfirmed-payment.png) |

| Admin: accounts | Admin: reports |
|---|---|
| ![Admin list of customers and accounts](docs/screenshots/admin-accounts.png) | ![Interest run and reports](docs/screenshots/admin-reports.png) |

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

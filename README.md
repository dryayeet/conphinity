# Conphinity Core Banking

Spring Boot 3.4.5 (Java 21) backend, PostgreSQL 16, Angular 19 frontend.

## Layout
- `src/main/java/com/conphinity/bank/` backend (config, security, model, dto, repository, service, job, controller, exception)
- `src/main/resources/db/migration/` Flyway V1 to V6
- `src/main/resources/db/bootstrap` and `db/bootstrap/create_app_role.sql`: runs before Flyway, outside the migrations
- `src/test/java/` unit tests and Testcontainers integration tests
- `frontend/` Angular app (karma tests in `src/app/**/*.spec.ts`)
- `deploy/nginx/` production reverse proxy
- `scripts/` `bootstrap-db.sh` and `provision-admin.sh`

## Quick start
1. Start PostgreSQL 16 and create the migration owner and the database (see the reply's Step 2).
2. `DB_APP_PASSWORD=... ./scripts/bootstrap-db.sh`
3. Export `DB_URL`, `FLYWAY_USER`, `FLYWAY_PASSWORD`, `DB_APP_PASSWORD`, `JWT_SECRET` (base64, 32+ bytes), `CORS_ALLOWED_ORIGINS`.
4. `mvn -B clean verify` (integration tests need Docker)
5. `mvn spring-boot:run`
6. `PROVISION_ADMIN_EMAIL=... ./scripts/provision-admin.sh` to create an admin
7. `cd frontend && npm install && npm start` (http://localhost:4200)

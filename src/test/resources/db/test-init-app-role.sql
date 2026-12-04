-- Test-only. The production role is created by db/bootstrap/create_app_role.sql with an env password.
CREATE ROLE conphinity_app LOGIN PASSWORD 'test-only';

-- ============================================================================
-- Conphinity Core Banking - V2 Performance Indexes & Least-Privilege Grants
-- Precondition: role conphinity_app exists (see db/bootstrap/create_app_role.sql).
-- ============================================================================

-- 1. Operational & Analytical Indexes
CREATE INDEX idx_accounts_customer_id
    ON accounts (customer_id);

CREATE INDEX idx_accounts_status_type
    ON accounts (status, account_type);

-- Powers mini-statements & window-function running balance queries
CREATE INDEX idx_tx_account_date
    ON transactions (account_id, created_at DESC, transaction_id DESC);

-- Powers Monthly Interest Report filtering
CREATE INDEX idx_tx_type_date
    ON transactions (transaction_type, created_at);

-- Links debit & credit legs of a transfer quickly
CREATE INDEX idx_tx_reference_id
    ON transactions (reference_id);

-- Powers security audit queries by actor
CREATE INDEX idx_audit_actor_date
    ON audit_logs (actor_user_id, created_at DESC);

-- 2. Least-Privilege Grants (Immutable Ledger Enforcement)
GRANT USAGE ON SCHEMA public TO conphinity_app;

-- Mutable operational tables
GRANT SELECT, INSERT, UPDATE ON users, customers, accounts, shedlock TO conphinity_app;

-- Append-only tables: explicitly disallow UPDATE, DELETE, and TRUNCATE
GRANT SELECT, INSERT ON transactions, audit_logs TO conphinity_app;
REVOKE UPDATE, DELETE, TRUNCATE ON transactions, audit_logs FROM conphinity_app;

-- Sequence access for BIGSERIAL inserts
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO conphinity_app;

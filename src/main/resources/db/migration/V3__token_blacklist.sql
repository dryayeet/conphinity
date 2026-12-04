-- ============================================================================
-- Conphinity Core Banking - V3 Token revocation store (logout)
-- PostgreSQL-backed blacklist of revoked JWT ids (jti). Keeps Redis out of the stack.
-- Not a financial ledger, so DELETE is granted for purging expired rows.
-- ============================================================================

CREATE TABLE revoked_tokens (
    jti VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(user_id),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_revoked_tokens_expires_at
    ON revoked_tokens (expires_at);

GRANT SELECT, INSERT, DELETE ON revoked_tokens TO conphinity_app;

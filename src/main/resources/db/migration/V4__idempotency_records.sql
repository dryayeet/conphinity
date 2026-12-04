-- ============================================================================
-- Conphinity Core Banking - V4 General idempotency store
-- Covers operations that do not write to the ledger, starting with account opening.
-- Ledger operations (deposit, withdrawal, transfer) keep their keys on
-- transactions.idempotency_key, so this table does not touch them.
-- Rows are written once, when the operation completes, in the same transaction
-- as the operation itself. They are never updated or deleted.
-- ============================================================================

CREATE TABLE idempotency_records (
    record_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(user_id),
    operation VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(64) NOT NULL,
    response_status INT NOT NULL,
    response_body JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_idempotency_scope UNIQUE (user_id, operation, idempotency_key)
);

-- Append-only: only SELECT and INSERT are granted, so UPDATE and DELETE are not available.
GRANT SELECT, INSERT ON idempotency_records TO conphinity_app;

-- V2 granted sequence access only for sequences that existed then, so grant this one explicitly.
GRANT USAGE, SELECT ON SEQUENCE idempotency_records_record_id_seq TO conphinity_app;

-- ============================================================================
-- Conphinity Core Banking - V5 Index for statement ordering
-- The running-balance window orders by transaction_id within each account.
-- The existing idx_tx_account_date (account_id, created_at, transaction_id) does not
-- match that order, so this index serves the statement and balance queries.
-- ============================================================================

CREATE INDEX idx_tx_account_seq
    ON transactions (account_id, transaction_id);

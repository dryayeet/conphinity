-- ============================================================================
-- Conphinity Core Banking - V6 Login lockout window
-- After 5 consecutive failed passwords, users.locked_until is set to 15 minutes ahead.
-- Logins are refused until it passes. failed_login_attempts (V1) holds the running count.
-- ============================================================================

ALTER TABLE users
    ADD COLUMN locked_until TIMESTAMPTZ;

-- V25 — Identity login security (SEC-005).
--
-- Adds durable failed-login tracking and a temporary lockout horizon to the
-- `users` table. Additive only: no existing column is altered and no data is
-- destroyed. A temporary lockout (locked_until) auto-expires so an attacker
-- cannot permanently deny a legitimate account; the pre-existing permanent
-- `locked` flag (admin action) is unchanged.

ALTER TABLE users
    ADD COLUMN failed_login_attempts INTEGER NOT NULL DEFAULT 0;

ALTER TABLE users
    ADD COLUMN locked_until TIMESTAMPTZ;

-- Supports admin/oversight queries for currently locked accounts.
CREATE INDEX idx_users_locked_until ON users (locked_until);

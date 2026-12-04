-- V9 — Audit bounded context (Sprint 10).
--
-- Realises Blueprint §4 `audit_logs` (id, user_id -> users, append-only, indexes
-- on user_id / timestamp / (table_name, record_id)) and Blueprint §9 (WORM-style
-- DB trigger blocking UPDATE/DELETE plus SHA-256 hash chaining).
--
-- user_id is BIGINT, not UUID: Blueprint §4 mandates bigint identity PKs and
-- users.id is BIGINT, so a UUID FK could not be created. audit_logs.id is UUID
-- per the approved Sprint 10 decision (append-only, app-generated chain key).

CREATE TABLE audit_logs (
    id                UUID         PRIMARY KEY,
    user_id           BIGINT,
    timestamp         TIMESTAMPTZ  NOT NULL,
    table_name        VARCHAR(120) NOT NULL,
    record_id         VARCHAR(120) NOT NULL,
    action            VARCHAR(120) NOT NULL,
    outcome           VARCHAR(16)  NOT NULL,
    before_value_json JSONB,
    after_value_json  JSONB,
    error_code        VARCHAR(120),
    error_message     TEXT,
    previous_hash     VARCHAR(64),
    hash              VARCHAR(64)  NOT NULL,
    CONSTRAINT fk_audit_log_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT ck_audit_log_outcome CHECK (outcome IN ('SUCCESS','FAILURE')),
    CONSTRAINT ck_audit_log_hash CHECK (hash ~ '^[a-f0-9]{64}$'),
    CONSTRAINT ck_audit_log_previous_hash CHECK (previous_hash IS NULL OR previous_hash ~ '^[a-f0-9]{64}$')
);

-- Blueprint §4 required indexes.
CREATE INDEX idx_audit_log_user ON audit_logs(user_id);
CREATE INDEX idx_audit_log_timestamp ON audit_logs(timestamp);
CREATE INDEX idx_audit_log_table_record ON audit_logs(table_name, record_id);

-- Blueprint §9 WORM protection: append-only, UPDATE/DELETE rejected at the DB.
CREATE FUNCTION audit_logs_reject_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is append-only (Blueprint §9)';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_logs_worm
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit_logs_reject_mutation();

-- AUDIT_READ is convention-derived (CONTEXT_ACTION pattern); the Blueprint names
-- no audit permission code. Granted to ADMIN only (least privilege).
INSERT INTO permissions(code,description,created_by,updated_by) VALUES
 ('AUDIT_READ','View the immutable audit trail','system','system')
ON CONFLICT(code) DO NOTHING;

INSERT INTO role_permissions(role_id,permission_id)
SELECT r.id,p.id FROM roles r CROSS JOIN permissions p
WHERE r.role_name='ADMIN' AND p.code='AUDIT_READ'
ON CONFLICT DO NOTHING;

-- V30 — Explicit verification state for pre-registered stakeholder records.
--
-- A person recorded by an IO is NOT automatically verified. Verification is a
-- separate, auditable action performed by authorized registry staff. Only a
-- VERIFIED record may back an OWNER/CLAIMANT participant assignment or a
-- stakeholder account activation.
--
-- Additive only: existing rows default to UNVERIFIED, which is truthful.

ALTER TABLE persons ADD COLUMN verification_status VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED';
ALTER TABLE persons ADD COLUMN verified_at TIMESTAMPTZ;
ALTER TABLE persons ADD COLUMN verified_by BIGINT;

ALTER TABLE persons ADD CONSTRAINT ck_persons_verification
    CHECK (verification_status IN ('UNVERIFIED', 'VERIFIED'));
ALTER TABLE persons ADD CONSTRAINT fk_persons_verified_by
    FOREIGN KEY (verified_by) REFERENCES users (id);

CREATE INDEX idx_persons_case_verification ON persons (case_id, verification_status);

INSERT INTO permissions (code, description, created_by, updated_by) VALUES
    ('STAKEHOLDER_VERIFY',
     'Verify a pre-registered stakeholder record before assignment or activation',
     'system', 'system')
ON CONFLICT (code) DO NOTHING;

-- Separation of duties: registry oversight verifies identity; the IO records it.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r CROSS JOIN permissions p
WHERE r.role_name IN ('TRIBUNAL_CLERK', 'ADMIN')
  AND p.code = 'STAKEHOLDER_VERIFY'
ON CONFLICT (role_id, permission_id) DO NOTHING;

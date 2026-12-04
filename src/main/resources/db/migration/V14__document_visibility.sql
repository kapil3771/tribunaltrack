-- V14 — Participant-scoped document visibility (Patch E3).
--
-- Documents previously had no visibility metadata, so every read stayed on the
-- owner/oversight record-scope check. This adds the smallest additive model that
-- can express the three software access scopes (these are prototype
-- access-control categories, not statutory classifications):
--
--   OWNER_OVERSIGHT_ONLY      creator + ADMIN/TRIBUNAL_CLERK only (legacy default)
--   ASSIGNED_CASE_PARTICIPANTS active assigned participant on the document's case
--   ASSIGNED_INSURER_POLICY   only an insurer assigned to the document's policy
--
-- Legacy rows default to the restrictive scope so nothing is exposed implicitly.
-- A policy-scoped document must reference a policy on the same case; the
-- composite FK (insurance_policy_id, case_id) reuses V12's
-- uq_insurance_policies_id_case and enforces that at the database level.

ALTER TABLE documents
    ADD COLUMN visibility VARCHAR(40) NOT NULL DEFAULT 'OWNER_OVERSIGHT_ONLY',
    ADD COLUMN insurance_policy_id BIGINT;

ALTER TABLE documents
    ADD CONSTRAINT ck_document_visibility CHECK (visibility IN
        ('OWNER_OVERSIGHT_ONLY','ASSIGNED_CASE_PARTICIPANTS','ASSIGNED_INSURER_POLICY'));

-- Policy scope is exactly the case where a policy is required; no other scope
-- may carry an (invented) policy association.
ALTER TABLE documents
    ADD CONSTRAINT ck_document_policy_scope CHECK (
        (visibility = 'ASSIGNED_INSURER_POLICY') = (insurance_policy_id IS NOT NULL));

ALTER TABLE documents
    ADD CONSTRAINT fk_document_policy
    FOREIGN KEY (insurance_policy_id, case_id)
    REFERENCES insurance_policies (id, case_id);

CREATE INDEX idx_document_policy ON documents (insurance_policy_id);

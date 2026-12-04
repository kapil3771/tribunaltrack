-- V13 — Insurance-policy scope on Form XI submissions (Patch E2).
--
-- Patch E0 designed policy-scoped insurer assignments; Patch E1 read scoping
-- could not enforce the policy boundary for Form XI because the submission did
-- not record which policy the insurer's decision applied to. This adds a
-- nullable policy reference:
--   * XI  — set by the application to the assigned policy (same-case enforced by
--           the composite FK; non-null enforced in FormSubmissionService for new
--           submissions).
--   * all other forms — left NULL; no policy association is invented.
-- The column is nullable so historical Form XI rows (which predate the policy
-- model) remain valid; those rows are deliberately invisible to participants
-- until an authoritative mapping exists.

ALTER TABLE form_submissions
    ADD COLUMN insurance_policy_id BIGINT;

-- V12 added UNIQUE (id, case_id) on insurance_policies precisely to allow this
-- composite FK, which proves the referenced policy belongs to the submission's case.
ALTER TABLE form_submissions
    ADD CONSTRAINT fk_form_submission_policy
    FOREIGN KEY (insurance_policy_id, case_id)
    REFERENCES insurance_policies (id, case_id);

CREATE INDEX idx_forms_policy ON form_submissions (insurance_policy_id);

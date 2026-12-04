-- V17 — Reasoned case closure and revival (Decision Record
-- docs/decisions/MACT_POST_AWARD_LIFECYCLE.md, Decision D; grounded in
-- Annexure XIII clause 38(3) and docs/LEGAL_PROCESS.md §10).
--
-- Case closure stops being an unconditional workflow transition. A closed matter
-- records its closure basis and the evidence/order reference relied on, and can
-- be revived with an order reference. None of this depends on award status: the
-- award is not changed by closing or reviving a case.
--
-- This migration is additive and does not rewrite V1–V16 or existing rows.

ALTER TABLE cases
    ADD COLUMN closure_basis VARCHAR(30),
    ADD COLUMN closure_evidence_reference VARCHAR(500),
    ADD COLUMN closure_reason VARCHAR(1000),
    ADD COLUMN closed_at TIMESTAMPTZ,
    ADD COLUMN status_before_closure VARCHAR(30),
    ADD COLUMN revived_at TIMESTAMPTZ,
    ADD COLUMN revival_order_reference VARCHAR(500);

ALTER TABLE cases
    ADD CONSTRAINT ck_cases_closure_basis
    CHECK (closure_basis IS NULL OR closure_basis IN ('COMPLIANCE_COMPLETED', 'STAYED_ON_APPEAL'));

ALTER TABLE cases
    ADD CONSTRAINT ck_cases_closed_at
    CHECK ((closure_basis IS NULL) = (closed_at IS NULL));

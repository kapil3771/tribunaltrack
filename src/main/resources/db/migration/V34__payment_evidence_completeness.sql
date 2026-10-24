-- PostgreSQL CHECK accepts UNKNOWN. Explicitly require a version when evidence
-- is supplied; retain legacy reported payments whose evidence is entirely NULL.
-- No payment/business row is rewritten. Invalid existing rows abort atomically.
ALTER TABLE disbursement_payments DROP CONSTRAINT ck_payment_evidence;
ALTER TABLE disbursement_payments ADD CONSTRAINT ck_payment_evidence CHECK (
    (evidence_document_id IS NULL AND evidence_version_number IS NULL AND evidence_content_hash IS NULL) OR
    (evidence_document_id IS NOT NULL AND evidence_version_number IS NOT NULL AND
     evidence_version_number > 0 AND evidence_content_hash IS NOT NULL));

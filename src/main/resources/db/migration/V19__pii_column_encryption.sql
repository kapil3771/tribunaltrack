-- SEC-001: application-level encryption of person PII.
--
-- These columns are widened (never dropped/renamed) to hold the Base64 AES-256-GCM
-- envelope written by the JPA AttributeConverters. Existing plaintext values remain
-- readable during the transition and are converted by PiiBackfillService; no data is
-- altered by this migration itself.
--
-- Envelope overhead: 12-byte nonce + 16-byte tag, Base64-encoded, plus the
-- "enc:v1:" prefix (~overhead factor 4/3 on nonce+ciphertext+tag).

ALTER TABLE persons ALTER COLUMN aadhaar_number TYPE VARCHAR(128);
ALTER TABLE persons ALTER COLUMN pan_number     TYPE VARCHAR(128);
ALTER TABLE persons ALTER COLUMN mobile_number  TYPE VARCHAR(256);
ALTER TABLE persons ALTER COLUMN email          TYPE VARCHAR(512);
ALTER TABLE persons ALTER COLUMN address        TYPE VARCHAR(2048);

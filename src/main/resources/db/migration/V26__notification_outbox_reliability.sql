-- V26 — Notification outbox reliability (NOTIF-002).
--
-- V24 created the durable outbox but delivery was best-effort: a publish
-- failure left the row FAILED with no retry, backoff, or dead-letter state.
-- This migration adds the scheduling columns a relay worker needs. It is
-- additive; V1–V25 and existing rows are not rewritten. Existing FAILED rows
-- get next_attempt_at = occurred_at so they are eligible for a bounded retry.
--
-- Product decision (recorded, not statutory): retry count/backoff are
-- application-configured defaults (notification.delivery.*), because no
-- authoritative source fixes a delivery-retry policy. Delivery is
-- at-least-once; consumers must be idempotent on (source_event_id, type),
-- which the outbox already guarantees by unique constraint.

ALTER TABLE notification_events ADD COLUMN next_attempt_at TIMESTAMPTZ;
ALTER TABLE notification_events ADD COLUMN dead_lettered_at TIMESTAMPTZ;
ALTER TABLE notification_events ADD COLUMN claimed_by VARCHAR(100);
ALTER TABLE notification_events ADD COLUMN claimed_at TIMESTAMPTZ;

UPDATE notification_events SET next_attempt_at = occurred_at WHERE next_attempt_at IS NULL;

ALTER TABLE notification_events DROP CONSTRAINT ck_notification_status;
ALTER TABLE notification_events ADD CONSTRAINT ck_notification_status
    CHECK (status IN ('PENDING', 'DISPATCHED', 'FAILED', 'DEAD_LETTER'));

CREATE INDEX idx_notification_due ON notification_events (status, next_attempt_at);

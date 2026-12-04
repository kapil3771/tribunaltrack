-- CERTIFIED_COPY_ISSUED (21 characters) is already an allowed order status in
-- V20, but its VARCHAR(20) column cannot store it. Widen only the column;
-- preserve every record and the existing status/pronouncement/copy constraints.
ALTER TABLE reasoned_orders ALTER COLUMN status TYPE VARCHAR(32);

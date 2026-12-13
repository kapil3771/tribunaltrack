-- Synthetic V30 fixture, loaded only by FlywayV30UpgradeIT into its new container.
-- Reproduces case 3's two active Owners without copying any developer/production data.
INSERT INTO users (id, username, password_hash, role_id)
SELECT fixture.id, fixture.username, 'synthetic-test-hash', r.id
FROM (VALUES (100, 'a2.io', 'IO'), (101, 'a2.admin', 'ADMIN'),
             (102, 'a2.clerk', 'TRIBUNAL_CLERK'), (103, 'a2.owner.one', 'OWNER'),
             (104, 'a2.owner.two', 'OWNER'), (105, 'a2.claimant', 'CLAIMANT'),
             (106, 'a2.insurer', 'INSURANCE_OFFICER'), (107, 'a2.slsa', 'SLSA_REP'))
     AS fixture(id, username, role_name)
JOIN roles r ON r.role_name=fixture.role_name;

INSERT INTO cases (id, fir_number, police_station, accident_date, current_status, created_by)
VALUES (3, 'A2-LEGACY-3', 'A2 Test Police Station', '2026-01-01', 'REGISTERED', 'a2.io'),
       (4, 'A2-OTHER-4', 'A2 Test Police Station', '2026-01-02', 'REGISTERED', 'a2.io');

INSERT INTO persons (id, case_id, full_name, verification_status, verified_at, verified_by)
VALUES (31, 3, 'Synthetic Owner One', 'VERIFIED', '2026-01-03T00:00:00Z', 100),
       (32, 3, 'Synthetic Owner Two', 'VERIFIED', '2026-01-03T00:00:00Z', 102),
       (33, 3, 'Synthetic Unverified Victim', 'UNVERIFIED', NULL, NULL),
       (34, 3, 'Synthetic Verified Claimant', 'VERIFIED', '2026-01-04T00:00:00Z', 101),
       (35, 4, 'Synthetic Other Case Person', 'UNVERIFIED', NULL, NULL);

INSERT INTO case_stakeholders (case_id, person_id, role)
VALUES (3, 31, 'OWNER'), (3, 32, 'OWNER'), (3, 32, 'DRIVER'),
       (3, 33, 'VICTIM'), (3, 34, 'CLAIMANT'), (4, 35, 'VICTIM');

INSERT INTO vehicles (id, case_id, registration_number, owner_person_id, driver_person_id)
VALUES (41, 3, 'A2-TEST-VEHICLE', 32, 32);
INSERT INTO insurance_policies (id, case_id, vehicle_id, policy_number, insurer_name)
VALUES (51, 3, 41, 'A2-TEST-POLICY', 'Synthetic Test Insurer');

INSERT INTO case_participants
    (id, case_id, user_id, participant_role, person_id, verification_status,
     insurance_policy_id, assigned_by, assigned_at, revoked_at)
VALUES (61, 3, 103, 'OWNER', 31, 'VERIFIED', NULL, 100, '2026-01-05T00:00:00Z', NULL),
       (62, 3, 104, 'OWNER', 32, 'VERIFIED', NULL, 102, '2026-01-05T00:00:00Z', NULL),
       (63, 3, 105, 'CLAIMANT', 33, 'UNVERIFIED', NULL, 101,
        '2026-01-05T00:00:00Z', '2026-01-06T00:00:00Z'),
       (64, 3, 105, 'CLAIMANT', 34, 'VERIFIED', NULL, 101, '2026-01-07T00:00:00Z', NULL),
       (65, 3, 106, 'INSURER', NULL, 'UNVERIFIED', 51, 100, '2026-01-07T00:00:00Z', NULL),
       (66, 3, 107, 'SLSA', NULL, 'UNVERIFIED', NULL, 102, '2026-01-07T00:00:00Z', NULL);

INSERT INTO refresh_tokens (id, user_id, token_hash, issued_at, expires_at)
VALUES (71, 103, 'a2-synthetic-refresh-hash', '2026-01-07T00:00:00Z', '2027-01-07T00:00:00Z');

INSERT INTO stakeholder_activations
    (id, case_id, person_id, participant_role, username, token_hash, status,
     attempts, expires_at, consumed_at, consumed_user_id, issued_by)
VALUES (81, 3, 33, 'CLAIMANT', 'a2.pending', repeat('1', 64), 'PENDING',
        2, '2027-01-07T00:00:00Z', NULL, NULL, 100),
       (82, 3, 31, 'OWNER', 'a2.owner.one', repeat('2', 64), 'CONSUMED',
        0, '2026-01-07T00:00:00Z', '2026-01-05T00:00:00Z', 103, 102);

INSERT INTO form_submissions (id, case_id, form_number, payload_json, submitted_by, submitted_at, status)
VALUES (91, 3, 'I', '{"fixture":"A2"}', 100, '2026-01-08T00:00:00Z', 'SUBMITTED');
INSERT INTO form_copies
    (id, form_submission_id, case_id, recipient_kind, recipient_user_id,
     recipient_label, status, delivered_at, acknowledged_at)
VALUES (101, 91, 3, 'INTERNAL_USER', 103, 'Synthetic Owner copy', 'DELIVERED',
        '2026-01-08T00:00:00Z', NULL),
       (102, 91, 3, 'INTERNAL_USER', 105, 'Synthetic Claimant copy', 'ACKNOWLEDGED',
        '2026-01-08T00:00:00Z', '2026-01-09T00:00:00Z');

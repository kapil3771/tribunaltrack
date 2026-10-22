-- Additive correction of V28's grant ordering and V30's verification workflow.
-- Applied migrations and all existing records, accounts and tokens stay intact.

-- Routine identity/relationship verification belongs to authorized investigating
-- staff. The service still requires the IO's own case scope. Clerk/Admin grants
-- remain available for discrepancy handling and oversight.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.role_name = 'IO' AND p.code = 'STAKEHOLDER_VERIFY'
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- V28 attempted this grant before FORM_COPY_READ existed. Grant it now without
-- broadening general case/form access or copy-management authority.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.role_name IN ('OWNER', 'CLAIMANT') AND p.code = 'FORM_COPY_READ'
ON CONFLICT (role_id, permission_id) DO NOTHING;

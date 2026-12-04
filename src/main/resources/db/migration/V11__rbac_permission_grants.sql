-- V11 — RBAC permission grants for Case Registry and Investigation (Patch A).
--
-- Context: V3__caseregistry.sql and V4__investigation.sql seed the permission
-- *codes* for the Case Registry and Investigation endpoints, but neither ever
-- inserted the matching role_permissions grants. As a result every
-- /api/v1/cases, /stakeholders, /vehicles, /insurance-policies and
-- /investigation endpoint answered 403 for every seeded role, and the
-- record-scope checks in CaseAccessService were unreachable in a running
-- system (unit tests install authorities directly and never noticed).
--
-- This migration adds only the missing grants. It creates no new permission
-- codes, no roles, no schema, and does not touch V2–V10. It is idempotent
-- (ON CONFLICT DO NOTHING) so re-application or partial seeds are safe.
--
-- Mapping (derived from the Blueprint §9 RBAC/record-scope intent, the LP actor
-- list in V2, and the statutory "Submitted By" roles already encoded in V5/V6
-- grants). Least privilege: a role receives only what its statutory function
-- needs; identity-management permissions are deliberately unchanged.
--
--   IO               : captures the DAR — full Case Registry write + Investigation
--                      write/verify (police author the case file).
--   TRIBUNAL_CLERK   : registry oversight — read the file and amend case
--                      particulars; no party/vehicle/policy or investigation writes.
--   INSURANCE_OFFICER: read-only case visibility (participates through Form XI,
--                      not the case registry).
--   SLSA_REP         : read-only case visibility.
--   ADMIN            : full registry + investigation administration.
--
-- Unresolved (flagged in the Patch A report): the Blueprint does not state
-- whether INSURANCE_OFFICER or SLSA_REP should hold any Case Registry write
-- grant. Omitted here under least privilege pending an explicit decision.

-- ADMIN — every Case Registry and Investigation permission.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.role_name = 'ADMIN'
  AND p.code IN (
      'CASE_READ', 'CASE_CREATE', 'CASE_UPDATE',
      'STAKEHOLDER_READ', 'STAKEHOLDER_CREATE', 'STAKEHOLDER_UPDATE', 'STAKEHOLDER_DELETE',
      'VEHICLE_READ', 'VEHICLE_CREATE', 'VEHICLE_UPDATE',
      'INSURANCE_READ', 'INSURANCE_CREATE', 'INSURANCE_UPDATE',
      'INVESTIGATION_READ', 'INVESTIGATION_WRITE', 'INVESTIGATION_VERIFY')
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- IO (Investigating Officer of Police) — authors the case file and the DAR.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.role_name = 'IO'
  AND p.code IN (
      'CASE_READ', 'CASE_CREATE', 'CASE_UPDATE',
      'STAKEHOLDER_READ', 'STAKEHOLDER_CREATE', 'STAKEHOLDER_UPDATE', 'STAKEHOLDER_DELETE',
      'VEHICLE_READ', 'VEHICLE_CREATE', 'VEHICLE_UPDATE',
      'INSURANCE_READ', 'INSURANCE_CREATE', 'INSURANCE_UPDATE',
      'INVESTIGATION_READ', 'INVESTIGATION_WRITE', 'INVESTIGATION_VERIFY')
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- TRIBUNAL_CLERK — registry oversight: read the file, amend case particulars.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.role_name = 'TRIBUNAL_CLERK'
  AND p.code IN (
      'CASE_READ', 'CASE_UPDATE',
      'STAKEHOLDER_READ',
      'VEHICLE_READ',
      'INSURANCE_READ',
      'INVESTIGATION_READ')
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- INSURANCE_OFFICER and SLSA_REP — read-only case visibility.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.role_name IN ('INSURANCE_OFFICER', 'SLSA_REP')
  AND p.code IN (
      'CASE_READ',
      'STAKEHOLDER_READ',
      'VEHICLE_READ',
      'INSURANCE_READ',
      'INVESTIGATION_READ')
ON CONFLICT (role_id, permission_id) DO NOTHING;

#!/usr/bin/env bash
# Synthetic demo data for TribunalTrack. Creates demo users (admin api), one case,
# claimant/respondent/insurer participants, a hearing + served notice, and prints
# every id. No real PII: names, numbers and addresses are fabricated.
#
# Requires: a running backend, `curl`, `jq`.
set -euo pipefail

BASE="${TT_BASE_URL:-http://localhost:8080}"
ADMIN_USER="${TT_ADMIN_USER:-admin}"
ADMIN_PASS="${TT_ADMIN_PASSWORD:-admin-demo-password-1}"
PW="demo-password-1"

jqr() { jq -r "$1"; }

login() { # username password -> token
  curl -sf -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"$2\"}" | jqr '.accessToken'
}

provision() { # adminToken username role
  code=$(curl -s -o /tmp/tt_user.json -w '%{http_code}' -X POST "$BASE/api/v1/users" \
    -H "Authorization: Bearer $1" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$2\",\"password\":\"$PW\",\"displayName\":\"$2\",\"email\":\"$2@example.test\",\"role\":\"$3\"}")
  if [ "$code" != "201" ] && [ "$code" != "409" ]; then
    echo "provision $2 failed: $code $(cat /tmp/tt_user.json)" >&2; exit 1
  fi
}

echo ">> logging in as admin"
ADMIN_TOKEN="$(login "$ADMIN_USER" "$ADMIN_PASS")"
echo ">> provisioning synthetic users"
provision "$ADMIN_TOKEN" demo.io1 IO
provision "$ADMIN_TOKEN" demo.clerk1 TRIBUNAL_CLERK
provision "$ADMIN_TOKEN" demo.insurer1 INSURANCE_OFFICER

IO_TOKEN="$(login demo.io1 "$PW")"
CLERK_TOKEN="$(login demo.clerk1 "$PW")"
INSURER_TOKEN="$(login demo.insurer1 "$PW")"

echo ">> registering case"
CASE_ID=$(curl -sf -X POST "$BASE/api/v1/cases" -H "Authorization: Bearer $IO_TOKEN" \
  -H 'Content-Type: application/json' -d '{
    "firNumber":"DEMO/2026/001","firDate":"2026-02-02","policeStation":"Demo Police Station",
    "section":"279 IPC","accidentDate":"2026-02-05","accidentPlace":"NH-48",
    "natureOfAccident":"INJURY"}' | jqr '.id')

VICTIM_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/stakeholders" -H "Authorization: Bearer $IO_TOKEN" \
  -H 'Content-Type: application/json' -d '{"role":"VICTIM","name":"Ravi Kumar","mobile":"9000000001"}' | jqr '.id')
CLAIMANT_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/stakeholders" -H "Authorization: Bearer $IO_TOKEN" \
  -H 'Content-Type: application/json' -d '{"role":"CLAIMANT","name":"Ravi Kumar","mobile":"9000000001"}' | jqr '.id')
OWNER_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/stakeholders" -H "Authorization: Bearer $IO_TOKEN" \
  -H 'Content-Type: application/json' -d '{"role":"OWNER","name":"Suresh Rao"}' | jqr '.id')

VEHICLE_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/vehicles" -H "Authorization: Bearer $IO_TOKEN" \
  -H 'Content-Type: application/json' -d "{\"registrationNumber\":\"MH01AB1234\",\"offending\":true,\"driverPersonId\":$OWNER_ID,\"ownerPersonId\":$OWNER_ID}" | jqr '.id')
POLICY_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/insurance" -H "Authorization: Bearer $IO_TOKEN" \
  -H 'Content-Type: application/json' -d "{\"vehicleId\":$VEHICLE_ID,\"policyNumber\":\"POL-DEMO-1\",\"period\":\"2025-04-01 to 2026-03-31\",\"insurerName\":\"Demo General Insurance\"}" | jqr '.id')

echo ">> creating a hearing and a served notice"
HEARING_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/hearings" -H "Authorization: Bearer $CLERK_TOKEN" \
  -H 'Content-Type: application/json' -d '{"purpose":"FIRST_HEARING","scheduledDate":"2026-04-01","scheduledTime":"11:00","location":"Court Room 1"}' | jqr '.id')
NOTICE_ID=$(curl -sf -X POST "$BASE/api/v1/cases/$CASE_ID/notices" -H "Authorization: Bearer $CLERK_TOKEN" \
  -H 'Content-Type: application/json' -d "{\"hearingId\":$HEARING_ID,\"noticeType\":\"HEARING_NOTICE\",\"addressee\":\"Demo General Insurance\",\"serviceMethod\":\"REGISTERED_POST\"}" | jqr '.id')
curl -sf -o /dev/null -X PATCH "$BASE/api/v1/notices/$NOTICE_ID/issue" -H "Authorization: Bearer $CLERK_TOKEN" \
  -H 'Content-Type: application/json' -d '{"issuedDate":"2026-03-20"}'
curl -sf -o /dev/null -X PATCH "$BASE/api/v1/notices/$NOTICE_ID/serve" -H "Authorization: Bearer $CLERK_TOKEN" \
  -H 'Content-Type: application/json' -d '{"servedDate":"2026-03-25","proofReference":"RPAD-DEMO-1"}'

echo
echo "== demo data ready (synthetic) =="
echo "caseId      = $CASE_ID"
echo "victimId    = $VICTIM_ID"
echo "claimantId  = $CLAIMANT_ID"
echo "ownerId     = $OWNER_ID"
echo "vehicleId   = $VEHICLE_ID"
echo "policyId    = $POLICY_ID"
echo "hearingId   = $HEARING_ID"
echo "noticeId    = $NOTICE_ID"
echo
echo "logins: demo.io1 / demo.clerk1 / demo.insurer1  (password: $PW)"
echo "Continue with docs/SWAGGER_API_TEST_GUIDE.md section 7.6 onward."

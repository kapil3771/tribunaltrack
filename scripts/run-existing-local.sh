#!/usr/bin/env bash
# Start the existing local database application without provisioning or migration.
# DB_PASSWORD must be the already provisioned database credential.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${DB_PASSWORD:?Supply the existing database password without printing it}"
KEYS_DIR="$PWD/.local-keys"
for key_file in jwt-private.pem jwt-public.pem pii-key.txt; do
  if [ ! -s "$KEYS_DIR/$key_file" ]; then
    echo "[run-existing-local] missing existing key file: $KEYS_DIR/$key_file" >&2
    exit 1
  fi
done
# Validate without replacing, chmodding or printing key material.
openssl pkey -in "$KEYS_DIR/jwt-private.pem" -check -noout >/dev/null 2>&1 || {
  echo '[run-existing-local] existing JWT private key is invalid' >&2; exit 1;
}
python3 - "$KEYS_DIR" <<'PY'
import base64, pathlib, subprocess, sys
p = pathlib.Path(sys.argv[1])
try:
    assert len(base64.b64decode((p / 'pii-key.txt').read_text().strip(), validate=True)) == 32
    private = subprocess.run(['openssl', 'pkey', '-in', str(p / 'jwt-private.pem'), '-pubout', '-outform', 'DER'], capture_output=True)
    public = subprocess.run(['openssl', 'pkey', '-pubin', '-in', str(p / 'jwt-public.pem'), '-outform', 'DER'], capture_output=True)
    assert private.returncode == public.returncode == 0 and private.stdout == public.stdout
except Exception:
    sys.exit('[run-existing-local] existing PII key or JWT key pair is invalid; no keys were changed')
PY
export DB_URL='jdbc:postgresql://localhost:55432/tribunaltrack'
export DB_USERNAME='tribunaltrack'
export JWT_PRIVATE_KEY_LOCATION="file:$KEYS_DIR/jwt-private.pem"
export JWT_PUBLIC_KEY_LOCATION="file:$KEYS_DIR/jwt-public.pem"
export PII_ENCRYPTION_KEY="$(cat "$KEYS_DIR/pii-key.txt")"
export DOCUMENT_STORAGE_TYPE='filesystem'
export DOCUMENT_STORAGE_ROOT="$PWD/data/documents"
export SPRING_PROFILES_ACTIVE='default'
echo '[run-existing-local] backend on 127.0.0.1:8081; existing schema validation; migrations and background jobs disabled'
exec ./gradlew bootRun --no-daemon --args='--server.address=127.0.0.1 --server.port=8081 --spring.flyway.enabled=false --spring.jpa.hibernate.ddl-auto=validate --app.bootstrap.initial-user.enabled=false --security.pii.backfill-on-startup=false --app.retention.enabled=false --notification.delivery.enabled=false --workflow.deadline-scan-cron=- --spring.autoconfigure.exclude=org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration'

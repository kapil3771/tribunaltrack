#!/usr/bin/env bash
#
# SEC-002 secret scan: fail if any tracked file carries private key material or an
# obvious committed secret file. Intended to run in CI and locally:
#
#     bash scripts/secret-scan.sh
#
# Synthetic, non-production test fixtures are explicitly allow-listed below and
# documented in docs/DEPLOYMENT.md. The scan never prints the matched contents —
# only the offending file path.
set -euo pipefail

# Allow-listed non-secret files:
#   - the checked-in RSA fixtures and the synthetic malformed-key string used by
#     SecretsStartupValidationTest (never production key material);
#   - .env.example, which carries only placeholder values (`change-me`, ...) and
#     is explicitly committed as a template.
allowlist_re='^(src/test/resources/keys/test-(private|public)\.pem|src/test/java/com/tribunaltrack/shared/config/SecretsStartupValidationTest\.java|\.env\.example)$'

is_allowlisted() {
  [[ "$1" =~ $allowlist_re ]]
}

fail=0

# 1) PEM private-key blocks anywhere in tracked file contents.
while IFS= read -r file; do
  [ -z "$file" ] && continue
  if is_allowlisted "$file"; then
    continue
  fi
  echo "::error::private key material committed in $file"
  fail=1
done < <(git grep -l -E -- '-----BEGIN ([A-Z0-9 ]+ )?PRIVATE KEY-----' || true)

# 2) Tracked secret-bearing files (env files, keystores, SSH private keys).
while IFS= read -r file; do
  [ -z "$file" ] && continue
  if is_allowlisted "$file"; then
    continue
  fi
  echo "::error::secret-bearing file committed: $file"
  fail=1
done < <(git ls-files | grep -iE '(^|/)(\.env(\..*)?|id_rsa|id_dsa|id_ecdsa|id_ed25519|[^/]*\.(jks|keystore|p12|pfx))$' || true)

if [ "$fail" -ne 0 ]; then
  echo "Secret scan FAILED: remove the offending material and inject it from the environment."
  exit 1
fi

echo "Secret scan passed: no committed secrets detected (allow-listed synthetic test fixtures ignored)."

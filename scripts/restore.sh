#!/usr/bin/env bash
# TribunalTrack restore (OPS-003) into a clean environment.
#
# Restores a pg_dump custom-format archive produced by scripts/backup.sh.
# WARNING: this drops and recreates all objects in the target database. Point it
# only at a clean/throwaway database, never at live production data.
#
# Usage:
#   DB_HOST=localhost DB_PORT=5432 DB_NAME=tribunaltrack_restore DB_USERNAME=tribunaltrack \
#   DB_PASSWORD=... RESTORE_DB_FILE=/var/backups/tribunaltrack/tribunaltrack-db-*.dump \
#   [DOCUMENT_STORAGE_ROOT=/var/lib/tribunaltrack/documents] scripts/restore.sh
#
# Exit codes: 0 success, 1 usage/config error, 2 restore failure.
set -euo pipefail

DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-5432}"
DB_NAME="${DB_NAME:?DB_NAME is required}"
DB_USERNAME="${DB_USERNAME:?DB_USERNAME is required}"
DB_PASSWORD="${DB_PASSWORD:?DB_PASSWORD is required}"
RESTORE_DB_FILE="${RESTORE_DB_FILE:?RESTORE_DB_FILE is required}"
DOCUMENT_STORAGE_ROOT="${DOCUMENT_STORAGE_ROOT:-}"

[ -f "$RESTORE_DB_FILE" ] || { echo "restore archive not found: $RESTORE_DB_FILE" >&2; exit 1; }

if [ -f "$RESTORE_DB_FILE.sha256" ]; then
  echo "[restore] verifying archive checksum"
  (cd "$(dirname "$RESTORE_DB_FILE")" && sha256sum -c "$(basename "$RESTORE_DB_FILE").sha256") 2>/dev/null \
    || (cd "$(dirname "$RESTORE_DB_FILE")" && shasum -a 256 -c "$(basename "$RESTORE_DB_FILE").sha256")
fi

echo "[restore] restoring into $DB_NAME@$DB_HOST:$DB_PORT"
PGPASSWORD="$DB_PASSWORD" pg_restore \
  --host="$DB_HOST" --port="$DB_PORT" --username="$DB_USERNAME" \
  --clean --if-exists --no-owner --no-privileges --exit-on-error \
  --dbname="$DB_NAME" "$RESTORE_DB_FILE" || exit 2

echo "[restore] database restored. Flyway history is included in the archive;"
echo "[restore] start the application and confirm /actuator/health and a Flyway 'no pending' log."

if [ -n "$DOCUMENT_STORAGE_ROOT" ]; then
  echo "[restore] restore the document archive (if taken) manually into: $DOCUMENT_STORAGE_ROOT"
fi
echo "[restore] complete."

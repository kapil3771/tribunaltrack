#!/usr/bin/env bash
# TribunalTrack backup (OPS-003).
#
# Backs up the two durable state stores:
#   1. PostgreSQL database  -> logical pg_dump custom-format archive
#   2. Document object store -> filesystem tar (only when the filesystem adapter
#      is in use; the default in-memory store is non-durable and has nothing to back up)
#
# Usage:
#   DB_HOST=localhost DB_PORT=5432 DB_NAME=tribunaltrack DB_USERNAME=tribunaltrack \
#   DB_PASSWORD=... BACKUP_DIR=/var/backups/tribunaltrack \
#   [DOCUMENT_STORAGE_ROOT=/var/lib/tribunaltrack/documents] scripts/backup.sh
#
# Exit codes: 0 success, 1 usage/config error, 2 dump failure.
set -euo pipefail

DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-5432}"
DB_NAME="${DB_NAME:-tribunaltrack}"
DB_USERNAME="${DB_USERNAME:?DB_USERNAME is required}"
DB_PASSWORD="${DB_PASSWORD:?DB_PASSWORD is required}"
BACKUP_DIR="${BACKUP_DIR:?BACKUP_DIR is required}"
DOCUMENT_STORAGE_ROOT="${DOCUMENT_STORAGE_ROOT:-}"

STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$BACKUP_DIR"

DB_FILE="$BACKUP_DIR/tribunaltrack-db-$STAMP.dump"
echo "[backup] dumping database $DB_NAME@$DB_HOST:$DB_PORT -> $DB_FILE"
PGPASSWORD="$DB_PASSWORD" pg_dump \
  --host="$DB_HOST" --port="$DB_PORT" --username="$DB_USERNAME" \
  --format=custom --no-owner --no-privileges \
  --file="$DB_FILE" "$DB_NAME" || exit 2

sha256sum "$DB_FILE" > "$DB_FILE.sha256" 2>/dev/null || shasum -a 256 "$DB_FILE" > "$DB_FILE.sha256"
echo "[backup] database archive sha256: $(cat "$DB_FILE.sha256")"

if [ -n "$DOCUMENT_STORAGE_ROOT" ] && [ -d "$DOCUMENT_STORAGE_ROOT" ]; then
  DOC_FILE="$BACKUP_DIR/tribunaltrack-documents-$STAMP.tar.gz"
  echo "[backup] archiving document store $DOCUMENT_STORAGE_ROOT -> $DOC_FILE"
  tar -czf "$DOC_FILE" -C "$DOCUMENT_STORAGE_ROOT" .
  sha256sum "$DOC_FILE" > "$DOC_FILE.sha256" 2>/dev/null || shasum -a 256 "$DOC_FILE" > "$DOC_FILE.sha256"
  echo "[backup] document archive sha256: $(cat "$DOC_FILE.sha256")"
else
  echo "[backup] DOCUMENT_STORAGE_ROOT unset/absent; skipping document archive (memory storage is non-durable)."
fi

echo "[backup] complete."

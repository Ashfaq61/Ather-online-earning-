#!/usr/bin/env bash
set -euo pipefail

# Verified PostgreSQL 17 rollback & restore script for AETHER AI + Paperclip
if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <path-to-backup.sql.gz[.gpg]>"
  exit 1
fi

TARGET_FILE="$1"
CONTAINER_NAME="${CONTAINER_NAME:-aether-postgres}"
DB_USER="${POSTGRES_USER:-aether}"
DB_NAME="${POSTGRES_DB:-aether_paperclip}"

if [[ ! -f "$TARGET_FILE" ]]; then
  echo "Error: Backup file '$TARGET_FILE' not found."
  exit 1
fi

if [[ -f "${TARGET_FILE}.sha256" ]]; then
  echo "[restore] Verifying SHA-256 checksum..."
  sha256sum -c "${TARGET_FILE}.sha256"
fi

TEMP_SQL_GZ=""
cleanup() {
  if [[ -n "$TEMP_SQL_GZ" && -f "$TEMP_SQL_GZ" ]]; then
    rm -f "$TEMP_SQL_GZ"
  fi
}
trap cleanup EXIT

INPUT_GZ="$TARGET_FILE"
if [[ "$TARGET_FILE" == *.gpg ]]; then
  if [[ -z "${BACKUP_PASSPHRASE_FILE:-}" || ! -f "${BACKUP_PASSPHRASE_FILE}" ]]; then
    echo "Error: Set BACKUP_PASSPHRASE_FILE to decrypt .gpg backup."
    exit 1
  fi
  TEMP_SQL_GZ="$(mktemp /tmp/aether_restore_XXXXXX.sql.gz)"
  gpg --batch --yes --passphrase-file "$BACKUP_PASSPHRASE_FILE" --decrypt "$TARGET_FILE" > "$TEMP_SQL_GZ"
  INPUT_GZ="$TEMP_SQL_GZ"
fi

echo "[restore] Rolling back '${DB_NAME}' from ${TARGET_FILE}..."
gunzip -c "$INPUT_GZ" | docker exec -i "$CONTAINER_NAME" psql -v ON_ERROR_STOP=1 -U "$DB_USER" -d "$DB_NAME"
echo "[restore] Rollback complete. Run /api/paperclip/status from Aether AI to verify."

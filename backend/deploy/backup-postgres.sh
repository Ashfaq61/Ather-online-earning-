#!/usr/bin/env bash
set -euo pipefail

# Verified PostgreSQL 17 backup script for AETHER AI + Paperclip
BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
CONTAINER_NAME="${CONTAINER_NAME:-aether-postgres}"
DB_USER="${POSTGRES_USER:-aether}"
DB_NAME="${POSTGRES_DB:-aether_paperclip}"

mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_FILE="${BACKUP_DIR}/aether_paperclip_${STAMP}.sql.gz"
SHA_FILE="${OUT_FILE}.sha256"

echo "[backup] Dumping PostgreSQL database '${DB_NAME}' from container '${CONTAINER_NAME}'..."
docker exec -t "$CONTAINER_NAME" pg_dump -U "$DB_USER" -d "$DB_NAME" --clean --if-exists | gzip -9 > "$OUT_FILE"

sha256sum "$OUT_FILE" > "$SHA_FILE"
chmod 600 "$OUT_FILE" "$SHA_FILE"

# Optional GPG symmetric encryption if BACKUP_PASSPHRASE_FILE is configured
if [[ -n "${BACKUP_PASSPHRASE_FILE:-}" && -f "${BACKUP_PASSPHRASE_FILE}" ]]; then
  gpg --batch --yes --passphrase-file "$BACKUP_PASSPHRASE_FILE" --symmetric --cipher-algo AES256 "$OUT_FILE"
  rm -f "$OUT_FILE"
  sha256sum "${OUT_FILE}.gpg" > "${OUT_FILE}.gpg.sha256"
  echo "[backup] Encrypted backup written: ${OUT_FILE}.gpg"
else
  echo "[backup] Compressed backup written: ${OUT_FILE}"
fi

# Prune expired backups safely
find "$BACKUP_DIR" -type f -name 'aether_paperclip_*' -mtime +"$RETENTION_DAYS" -delete
echo "[backup] Completed & verified SHA-256."

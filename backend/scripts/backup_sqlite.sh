#!/usr/bin/env bash
set -euo pipefail

# Automatic daily SQLite backup script using sqlite3 .backup (safe while server is running)
DB_PATH="${DB_PATH:-$(dirname "$0")/../data/vault.db}"
BACKUP_DIR="${BACKUP_DIR:-$(dirname "$0")/../backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"

mkdir -p "$BACKUP_DIR"

if [ ! -f "$DB_PATH" ]; then
  echo "Database file not found at $DB_PATH" >&2
  exit 1
fi

TIMESTAMP="$(date -u +%Y%m%d_%H%M%S)"
BACKUP_FILE="$BACKUP_DIR/vault_${TIMESTAMP}.db"

sqlite3 "$DB_PATH" ".backup '${BACKUP_FILE}'"
gzip -f "$BACKUP_FILE"

# Remove backups older than RETENTION_DAYS
find "$BACKUP_DIR" -name "vault_*.db.gz" -type f -mtime +"$RETENTION_DAYS" -delete

echo "Backup created: ${BACKUP_FILE}.gz"

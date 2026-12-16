#!/usr/bin/env bash
# Backs up a running Wishmas production stack: the PostgreSQL database (pg_dump custom format) and
# the uploads volume (Christmas Wall photos; avatars are in the database). Run from the repository root on the server:
#   ./scripts/backup.sh
# Files land in ./backups/ (git-ignored). Copy them OFF the server afterwards (see
# docs/BACKUP_AND_RESTORE.md). Nothing is deleted unless BACKUP_KEEP_DAYS is set.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

ENV_FILE="${ENV_FILE:-infrastructure/.env.production}"
COMPOSE=(docker compose -f infrastructure/compose.prod.yml --env-file "$ENV_FILE")
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p backups
umask 077

# Read the admin user and database name from the env file without printing anything secret.
ADMIN_USER="$(grep -E '^POSTGRES_ADMIN_USER=' "$ENV_FILE" | cut -d= -f2- || true)"
DB_NAME="$(grep -E '^POSTGRES_DB=' "$ENV_FILE" | cut -d= -f2- || true)"
ADMIN_USER="${ADMIN_USER:-pgadmin}"
DB_NAME="${DB_NAME:-wishmas}"

DB_FILE="backups/wishmas-db-$STAMP.dump"
echo "==> Database -> $DB_FILE"
# Streamed out of the container into the file (umask 077: readable by this user only).
# Custom format: compressed, restorable selectively with pg_restore.
"${COMPOSE[@]}" exec -T postgres pg_dump -U "$ADMIN_USER" -d "$DB_NAME" -Fc --no-password > "$DB_FILE"
"${COMPOSE[@]}" exec -T postgres pg_restore --list < "$DB_FILE" > /dev/null
echo "    verified: archive table of contents is readable"

UPLOADS_FILE="backups/wishmas-uploads-$STAMP.tar.gz"
echo "==> Uploads -> $UPLOADS_FILE"
"${COMPOSE[@]}" exec -T backend tar -czf - -C /var/lib/wishmas/uploads . > "$UPLOADS_FILE"
tar -tzf "$UPLOADS_FILE" > /dev/null
echo "    verified: archive is readable"

( cd backups && sha256sum "$(basename "$DB_FILE")" "$(basename "$UPLOADS_FILE")" > "wishmas-$STAMP.sha256" )

if [[ -n "${BACKUP_KEEP_DAYS:-}" ]]; then
    echo "==> Removing local backups older than $BACKUP_KEEP_DAYS days"
    find backups -maxdepth 1 -type f -name 'wishmas-*' -mtime +"$BACKUP_KEEP_DAYS" -print -delete
fi

echo "==> Done: $DB_FILE, $UPLOADS_FILE, backups/wishmas-$STAMP.sha256"

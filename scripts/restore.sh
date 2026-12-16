#!/usr/bin/env bash
# Restores a Wishmas backup made by scripts/backup.sh into an EMPTY production stack.
#   ./scripts/restore.sh backups/wishmas-db-<stamp>.dump backups/wishmas-uploads-<stamp>.tar.gz
#
# Safety: it never drops or overwrites data. It refuses to run when the target database already
# contains tables. To replace a live system, follow docs/BACKUP_AND_RESTORE.md (a fresh volume
# first, keeping the old one until the restore is verified).
#
# Order matters: start ONLY PostgreSQL before running this (the backend would create the schema):
#   docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production up -d postgres
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

DB_FILE="${1:?Usage: restore.sh <db.dump> [uploads.tar.gz]}"
UPLOADS_FILE="${2:-}"
ENV_FILE="${ENV_FILE:-infrastructure/.env.production}"
COMPOSE=(docker compose -f infrastructure/compose.prod.yml --env-file "$ENV_FILE")

ADMIN_USER="$(grep -E '^POSTGRES_ADMIN_USER=' "$ENV_FILE" | cut -d= -f2- || true)"
DB_NAME="$(grep -E '^POSTGRES_DB=' "$ENV_FILE" | cut -d= -f2- || true)"
ADMIN_USER="${ADMIN_USER:-pgadmin}"
DB_NAME="${DB_NAME:-wishmas}"

[[ -f "$DB_FILE" ]] || { echo "No such file: $DB_FILE" >&2; exit 1; }

# Verify against the checksum file written next to the backup, when it is there.
SUM_FILE="$(grep -l "$(basename "$DB_FILE")" "$(dirname "$DB_FILE")"/wishmas-*.sha256 2>/dev/null | head -n1 || true)"
if [[ -n "$SUM_FILE" ]]; then
    echo "==> Checking $SUM_FILE"
    ( cd "$(dirname "$SUM_FILE")" && sha256sum --check --ignore-missing "$(basename "$SUM_FILE")" )
fi

TABLES="$("${COMPOSE[@]}" exec -T postgres psql -U "$ADMIN_USER" -d "$DB_NAME" -At \
    -c "select count(*) from pg_tables where schemaname = 'public'")"
if [[ "$TABLES" != "0" ]]; then
    echo "Refusing to restore: database '$DB_NAME' already has $TABLES tables. Restore into a fresh volume." >&2
    exit 1
fi

echo "==> Restoring database from $DB_FILE"
"${COMPOSE[@]}" exec -T postgres pg_restore -U "$ADMIN_USER" -d "$DB_NAME" --exit-on-error --single-transaction < "$DB_FILE"
"${COMPOSE[@]}" exec -T postgres psql -U "$ADMIN_USER" -d "$DB_NAME" -At \
    -c "select 'migrations: ' || max(version::int) || ', users: ' || (select count(*) from users) from flyway_schema_history where success"

if [[ -n "$UPLOADS_FILE" ]]; then
    [[ -f "$UPLOADS_FILE" ]] || { echo "No such file: $UPLOADS_FILE" >&2; exit 1; }
    echo "==> Restoring uploads from $UPLOADS_FILE"
    "${COMPOSE[@]}" run --rm --no-deps -T --entrypoint sh backend \
        -c 'tar -xzf - -C /var/lib/wishmas/uploads' < "$UPLOADS_FILE"
fi

echo "==> Restore complete. Start the stack: docker compose -f infrastructure/compose.prod.yml --env-file $ENV_FILE up -d"

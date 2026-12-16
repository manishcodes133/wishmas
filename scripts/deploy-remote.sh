#!/usr/bin/env bash
# Runs ON THE SERVER, called by .github/workflows/deploy.yml from the deployment directory.
# Pulls the given images and restarts the production stack. Can also be run by hand to roll back:
#   BACKEND_IMAGE=ghcr.io/<owner>/wishmas-backend:<sha> WEB_IMAGE=ghcr.io/<owner>/wishmas-web:<sha> \
#     bash scripts/deploy-remote.sh < /dev/null
# Inputs (environment): BACKEND_IMAGE, WEB_IMAGE (required); GHCR_USER plus a registry token on stdin
# (optional: when present, logs in to ghcr.io for the pull and logs out afterwards).
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

: "${BACKEND_IMAGE:?Set BACKEND_IMAGE}"
: "${WEB_IMAGE:?Set WEB_IMAGE}"
export BACKEND_IMAGE WEB_IMAGE

ENV_FILE="infrastructure/.env.production"
COMPOSE=(docker compose -f infrastructure/compose.prod.yml --env-file "$ENV_FILE")

if [[ ! -f "$ENV_FILE" ]]; then
    echo "ERROR: $ROOT/$ENV_FILE is missing. Create it from infrastructure/production.env.example first." >&2
    exit 1
fi

# Registry login (needed while the GHCR packages are private).
TOKEN=""
if [[ ! -t 0 ]]; then TOKEN="$(cat)"; fi
if [[ -n "$TOKEN" && -n "${GHCR_USER:-}" ]]; then
    printf '%s' "$TOKEN" | docker login ghcr.io -u "$GHCR_USER" --password-stdin > /dev/null
    trap 'docker logout ghcr.io > /dev/null 2>&1 || true' EXIT
fi

echo "==> Deploying"
echo "    backend: $BACKEND_IMAGE"
echo "    web:     $WEB_IMAGE"

echo "==> Pulling images"
"${COMPOSE[@]}" pull backend web

# Also tag them with the compose defaults, so manual commands on the server (which don't set
# BACKEND_IMAGE / WEB_IMAGE) keep using the deployed release instead of a missing :latest image.
docker tag "$BACKEND_IMAGE" wishmas-backend:latest
docker tag "$WEB_IMAGE" wishmas-web:latest

# Back up before migrations run. Skipped on the very first deploy (nothing to back up) and when the
# backend is down (backup.sh reads uploads through it), so a fix for a broken release can still ship.
running="$("${COMPOSE[@]}" ps --services --status running 2>/dev/null || true)"
if grep -qx postgres <<< "$running" && grep -qx backend <<< "$running"; then
    echo "==> Backing up"
    BACKUP_KEEP_DAYS="${BACKUP_KEEP_DAYS:-14}" ./scripts/backup.sh
else
    echo "==> Database or backend not running: skipping backup"
fi

echo "==> Starting the stack"
"${COMPOSE[@]}" up -d --no-build --remove-orphans --wait --wait-timeout 300

echo "==> Health check"
for _ in $(seq 1 30); do
    if "${COMPOSE[@]}" exec -T backend curl -fsS http://127.0.0.1:8082/actuator/health/readiness > /dev/null 2>&1; then
        echo "    backend is ready"
        "${COMPOSE[@]}" ps
        echo "==> Removing unused images"
        docker image prune -af --filter "until=168h" > /dev/null || true
        echo "==> Deployed"
        exit 0
    fi
    sleep 5
done

echo "ERROR: backend did not become ready. Recent logs:" >&2
"${COMPOSE[@]}" logs --tail 100 backend >&2
exit 1

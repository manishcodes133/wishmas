#!/usr/bin/env bash
# Runs every build and test gate for Wishmas. Requires Docker (backend tests use Testcontainers).
# Usage: ./scripts/verify.sh
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "==> Backend: ./mvnw verify"
(cd "$ROOT/backend" && ./mvnw -B -q verify)

echo "==> Frontend: install, typecheck, lint, test, build"
(cd "$ROOT/frontend" && npm ci --no-audit --no-fund && npm run typecheck && npm run lint && npm test && npm run build)

echo "==> All checks passed"

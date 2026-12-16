# infrastructure/

Production deployment assets. Local development uses the root `docker-compose.yml` instead.

| File | Purpose |
|---|---|
| `compose.prod.yml` | The production stack: `web` (Caddy), `backend`, `postgres`, `redis`, with private networks and volumes |
| `production.env.example` | Template for `.env.production` (git-ignored); every value is required |
| `caddy/Caddyfile` | HTTPS, security headers and CSP, SPA hosting, proxy for `/api`, `/ws` and `/actuator/health` |
| `postgres/init/01-roles.sh` | First-start creation of `wishmas_owner` (migrations) and `wishmas_app` (data only) |

Images: `backend/Dockerfile` and `frontend/Dockerfile` (the latter is the Caddy `web` image).
Guides: `docs/PRODUCTION_DEPLOYMENT.md`, `docs/OPERATIONS.md`, `docs/BACKUP_AND_RESTORE.md`.

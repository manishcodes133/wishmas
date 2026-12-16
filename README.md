# Wishmas

Anonymous gifting and Secret Santa platform for organizations and private groups.

- **Backend:** Java 21, Spring Boot 4.2 (modular monolith) — `backend/`
- **Frontend:** React 19, TypeScript, Vite, Tailwind CSS — `frontend/`
- **Infrastructure:** PostgreSQL 17, Redis 7.4, Docker Compose

Docs: [Architecture](docs/ARCHITECTURE.md) · [Database](docs/DATABASE_DESIGN.md) ·
[API](docs/API_SPECIFICATION.md) · [Security](docs/SECURITY_REQUIREMENTS.md) ·
[Design system](docs/DESIGN_SYSTEM.md) · [Plan](docs/IMPLEMENTATION_PLAN.md) · [Dev instructions](docs/PRD.md)

Production: [Deployment](docs/PRODUCTION_DEPLOYMENT.md) · [Environment variables](docs/ENVIRONMENT_VARIABLES.md) ·
[Security](docs/SECURITY.md) · [Operations](docs/OPERATIONS.md) · [Backup & restore](docs/BACKUP_AND_RESTORE.md) ·
[Release checklist](docs/RELEASE_CHECKLIST.md)

## Prerequisites

- JDK 21 (Maven is not required — use the bundled `./mvnw`)
- Node.js 20+ and npm
- Docker Desktop (Compose v2)

## Quick start

```bash
# 1. Environment (then change the passwords in .env)
cp .env.example .env

# 2. Infrastructure: PostgreSQL on 127.0.0.1:5433, Redis on 127.0.0.1:6380
docker compose up -d
#    optional mail catcher (SMTP :1025, UI http://localhost:8025)
docker compose --profile mail up -d

# 3. Backend on http://localhost:8081 (runs Flyway migrations on start)
cd backend && ./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

# 4. Frontend on http://localhost:5173 (proxies /api, /actuator, /ws to the backend)
cd frontend && npm install && npm run dev
```

Ports default to 5433/6380/8081 to avoid clashing with other local PostgreSQL/Redis/8080 services;
change them in `.env` (and `DB_URL`) if needed.

## Useful URLs

| URL | What |
|---|---|
| http://localhost:5173 | Web app (landing page) |
| http://localhost:5173/design-system | Live design-system reference |
| http://localhost:5173/admin/system | Live backend status |
| http://localhost:8081/swagger-ui.html | Swagger UI |
| http://localhost:8081/v3/api-docs | OpenAPI JSON |
| http://localhost:8081/actuator/health | Health (db, redis, …) |
| http://localhost:8081/api/v1/system/info | Service info |

## Build and test

```bash
./scripts/verify.sh          # everything below, in order

cd backend && ./mvnw verify  # compile + unit/integration tests (Testcontainers: needs Docker)
cd frontend && npm run typecheck && npm run lint && npm test && npm run build
```

## Configuration

All settings come from environment variables; see `.env.example` (backend + Compose) and
`frontend/.env.example`. In the `dev` profile the backend imports the root `.env` automatically.
The `prod` profile has no defaults for secrets and fails fast if any are missing.
`.env` files are git-ignored — never commit secrets.

Authentication needs `JWT_SECRET` (base64, ≥ 32 bytes: `openssl rand -base64 48`); the backend
refuses to start without it. Verification and reset emails go to Mailpit in dev
(`docker compose --profile mail up -d`, UI on <http://localhost:8025>). See
[docs/AUTHENTICATION.md](docs/AUTHENTICATION.md) for flows and manual testing.

## Production

One host with Docker Compose: Caddy (HTTPS, SPA, reverse proxy), the backend, PostgreSQL and Redis.
Start with [docs/PRODUCTION_DEPLOYMENT.md](docs/PRODUCTION_DEPLOYMENT.md); the stack is
`infrastructure/compose.prod.yml` with `infrastructure/production.env.example` as its template.

## Project structure

```
backend/   com.wishmas.{common,config,security,auth,users,organizations,memberships,invitations,
           events,participants,wishlists,matching,chat,gifts,notifications,reminders,
           announcements,christmaswall,games,reveal,moderation,analytics,audit}
frontend/  src/{app,components,features,hooks,layouts,lib,routes,services,stores,types,utils}
docs/      architecture and specifications
infrastructure/  production: compose.prod.yml, Caddyfile, PostgreSQL role init, env template
scripts/   verify.sh (all checks), backup.sh, restore.sh
.github/   CI workflow (build gate; no deployment)
```

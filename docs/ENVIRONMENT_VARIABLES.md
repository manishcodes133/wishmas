# Environment variables

The backend reads everything from environment variables. In development the root `.env` is imported
automatically (`.env.example` is the template). In production, `infrastructure/compose.prod.yml` builds
the backend's environment from `infrastructure/.env.production` (template:
`infrastructure/production.env.example`). Both files are git-ignored. Never commit real values.

In the tables below, **Required (prod)** means the `prod` profile has no default for the variable, so
the backend refuses to start without it.

## 1. Production file (`infrastructure/.env.production`)

These are the variables an operator sets. Compose turns them into the backend's variables (§2).

| Variable | Required | Purpose |
|---|---|---|
| `WISHMAS_DOMAIN` | yes | The public host name, e.g. `gifts.example.org`. Caddy obtains its certificate. The backend's `FRONTEND_BASE_URL` and `CORS_ALLOWED_ORIGINS` are derived from it. |
| `ACME_EMAIL` | yes | Contact address for Let's Encrypt expiry notices. |
| `POSTGRES_DB` | no (`wishmas`) | Database name. |
| `POSTGRES_ADMIN_USER` | no (`pgadmin`) | PostgreSQL superuser. Used only for operations (backup, restore) and never given to the app. |
| `POSTGRES_ADMIN_PASSWORD` | yes | Its password. |
| `WISHMAS_OWNER_PASSWORD` | yes | Password of `wishmas_owner`, the schema owner. Only Flyway migrations use it. |
| `WISHMAS_APP_PASSWORD` | yes | Password of `wishmas_app`, the application role, which has data access only. |
| `REDIS_PASSWORD` | yes | Redis password (Redis is used for rate limiting). |
| `JWT_SECRET` | yes | Base64 of at least 32 random bytes (`openssl rand -base64 48`). Signs access tokens. |
| `MAIL_HOST`, `MAIL_PORT` (587), `MAIL_USERNAME`, `MAIL_PASSWORD` | yes | SMTP submission. STARTTLS is required in production. |
| `MAIL_FROM` | yes | Sender address. It must be allowed by your provider (SPF/DKIM). |
| `GOOGLE_CLIENT_ID` | no (empty) | OAuth **Web application** client ID from Google Cloud Console for "Sign in with Google". Empty hides the button. Authorized JavaScript origins must include `https://<domain>`. |
| `DB_POOL_MAX_SIZE` | no (10) | Connection pool size per backend instance. |
| `NOTIFICATION_RETENTION_DAYS` | no (180) | Age after which read notifications are deleted. `0` turns retention off. |
| `BACKEND_IMAGE`, `WEB_IMAGE` | no | Pre-built image tags to use instead of building on the server. |

PostgreSQL reads the two `WISHMAS_*_PASSWORD` values only on the very first start of an empty
volume. To change them later, see [SECURITY.md](SECURITY.md) §4.

## 2. Backend

Defaults marked *dev* apply outside the `prod` profile only.

### Core

| Variable | Default | Notes |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | Set to `prod` in production (the image does this). |
| `SERVER_PORT` | 8081 | API and WebSocket port. Keep it private; only the proxy talks to it. |
| `MANAGEMENT_PORT` | 8082 (prod) | Private port for probes, metrics and the scheduled-task list. Never publish it. |
| `WISHMAS_ENVIRONMENT` | `local` | Label shown by `/api/v1/system/info`. The prod profile sets `production`. |
| `LOG_LEVEL` | `INFO` (prod) | Level for `com.wishmas` loggers. |
| `API_DOCS_ENABLED` | dev `true`, prod `false` | Swagger UI and OpenAPI. Keep it off in production. |

### Database

| Variable | Default | Notes |
|---|---|---|
| `DB_URL` | dev `jdbc:postgresql://localhost:5433/wishmas` | **Required (prod).** |
| `DB_USERNAME` | dev `wishmas` | **Required (prod).** `wishmas_app` with the role split. |
| `DB_PASSWORD` | dev `wishmas` | **Required (prod).** |
| `FLYWAY_USER`, `FLYWAY_PASSWORD` | the `DB_*` values | Migration credentials (`wishmas_owner`). |
| `DB_POOL_MAX_SIZE` | 10 | |
| `DB_POOL_MIN_IDLE` | 2 | |
| `DB_QUERY_TIMEOUT` | 15s | Longest single query. |
| `DB_TRANSACTION_TIMEOUT` | 30s | Longest transaction. |

### Redis

| Variable | Default | Notes |
|---|---|---|
| `REDIS_HOST` | dev `localhost` | **Required (prod).** |
| `REDIS_PORT` | dev 6380, prod 6379 | |
| `REDIS_PASSWORD` | dev empty | **Required (prod).** |

### Authentication and URLs

| Variable | Default | Notes |
|---|---|---|
| `JWT_SECRET` | none | **Required in every environment**; the backend refuses to start with an invalid value. |
| `FRONTEND_BASE_URL` | dev `http://localhost:5173` | **Required (prod).** Used for links in e-mails (verification, reset, invitations, notifications). Must be `https://<domain>`. |
| `CORS_ALLOWED_ORIGINS` | dev `http://localhost:5173` | **Required (prod).** A comma-separated list of exact origins. It also sets the WebSocket allowed origins. |
| `AUTH_COOKIE_SECURE` | dev `false`, prod `true` | Must be `true` behind HTTPS. |
| `INVITATION_TTL` | 7d | How long an invitation link stays valid. |
| `INVITATION_RESEND_COOLDOWN` | 60s | Minimum time between resends of an invitation. |
| `INVITATION_MAX_RECIPIENTS` | 20 | Addresses per invitation request. |

### Mail

| Variable | Default | Notes |
|---|---|---|
| `MAIL_HOST`, `MAIL_PORT` | dev `localhost:1025` (Mailpit), prod port 587 | `MAIL_HOST` is **required (prod)**. |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | dev empty | **Required (prod).** |
| `MAIL_FROM` | dev `no-reply@wishmas.local` | **Required (prod).** |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | dev `false`, prod `true` | In prod, STARTTLS is required, not just attempted. |

### Jobs and limits

All jobs are safe to run on several instances at once.

| Variable | Default |
|---|---|
| `EVENT_SCHEDULER_ENABLED`, `EVENT_SCHEDULER_INTERVAL` | true, 60s |
| `NOTIFICATION_JOBS_ENABLED` | true |
| `NOTIFICATION_EMAIL_INTERVAL`, `NOTIFICATION_REMINDER_INTERVAL` | 15s, 60s |
| `NOTIFICATION_EMAIL_BATCH_SIZE`, `NOTIFICATION_MAX_ATTEMPTS` | 20, 5 |
| `NOTIFICATION_RETENTION_DAYS` | 180 |
| `CARDS_DELIVERY_ENABLED`, `CARDS_DELIVERY_INTERVAL`, `CARDS_PER_DAY` | true, 60s, 20 |
| `REVEAL_SCHEDULER_ENABLED`, `REVEAL_SCHEDULER_INTERVAL` | true, 60s |
| `CHAT_MESSAGES_PER_MINUTE`, `CHAT_REPORTS_PER_HOUR` | 20, 10 |
| `WALL_POSTS_PER_HOUR`, `WALL_COMMENTS_PER_HOUR`, `WALL_REPORTS_PER_HOUR`, `WALL_AUTO_HIDE_REPORTS` | 10, 60, 10, 3 |

### Storage

| Variable | Default | Notes |
|---|---|---|
| `STORAGE_TYPE` | `local` | The only implementation. Uses a directory on a persistent volume. |
| `STORAGE_LOCAL_DIR` | dev `data/uploads`, prod `/var/lib/wishmas/uploads` | Christmas Wall photos. Back it up. |

## 3. Frontend (build time)

| Variable | Default | Notes |
|---|---|---|
| `VITE_API_BASE_URL` | empty | Empty means the API is on the same origin, which is the supported production layout. If you set an API on another origin, also update `CORS_ALLOWED_ORIGINS` and the CSP `connect-src` in the Caddyfile. It is baked into the bundle, so it must not be secret. |
| `BACKEND_URL` | `http://localhost:8081` | Dev server proxy target only. |

## 4. Caddy (`web` service)

| Variable | Notes |
|---|---|
| `WISHMAS_DOMAIN` | Site address and the CSP `connect-src` WebSocket origin. |
| `ACME_EMAIL` | ACME account e-mail. |

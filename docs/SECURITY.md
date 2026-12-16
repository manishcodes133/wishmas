# Security

This is the operator-facing summary of how Wishmas is protected and what an operator must do.
Requirements and per-phase detail are in [SECURITY_REQUIREMENTS.md](SECURITY_REQUIREMENTS.md); the
platform-admin model is in [PLATFORM_ADMIN.md](PLATFORM_ADMIN.md). Report vulnerabilities privately
to the maintainers, not in public issues.

## 1. Controls in place

Each row gives the status from the Phase 18 review: **R** = implemented and present in configuration,
**M** = needs the owner's manual verification on the deployed system.

| Area | Control | Status |
|---|---|---|
| Passwords | BCrypt, cost 12, behind a delegating encoder so the algorithm can be upgraded. Policy enforced on the server. | R |
| Access tokens | HS256 JWT, 15-minute lifetime, kept in memory only (never in local storage). | R |
| Refresh tokens | Random, stored only as a hash, 7 days. Rotated on every use, and reuse outside a short grace period revokes the whole session family. Sent in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to the auth paths. | R |
| Sign-out, password reset, suspension, role change | Sign-out revokes the session. A password reset, a suspension or a role change revokes **all** of that user's sessions. | R |
| CSRF | The API is stateless with bearer tokens. The only cookie endpoints (refresh, logout) require `SameSite=Strict`, a custom header and an allow-listed `Origin`. | R |
| CORS and WebSocket origins | An exact-origin allow-list (`CORS_ALLOWED_ORIGINS`), also applied to the `/ws` handshake. | R |
| Account state | Each authenticated request and each STOMP CONNECT and SEND re-checks that the account is active, so suspension takes effect immediately. | R |
| E-mail verification and password reset | Single-use tokens, stored as hashes, with an expiry. The responses don't reveal whether an account exists. | R |
| Brute force | Redis rate limits on login (per e-mail and per IP), registration, verification, password reset, refresh, invitation lookup, and every user-generated-content action (chat, wall, cards, games, reports, moderation). | R |
| Authorization | Deny by default. Organization and event access is checked in services against memberships and participations (tenant isolation). Platform roles are read from the database on each call. | R |
| Secret Santa privacy | Only the giver sees their recipient. Chat personas hide identities. Assignments never appear in admin, moderation or analytics responses. Revealing a reported author is admin-only, needs a written justification, and is audited. | R |
| SQL injection | Parameterised JDBC and JPA throughout. The few dynamic fragments are fixed allow-lists of column names. LIKE patterns are escaped. | R |
| XSS | React escapes all output; there is no `dangerouslySetInnerHTML`. HTML e-mails escape every user value. The SPA's CSP has no inline or eval scripts (the theme script is a static file). | R |
| Security headers | **Edge (Caddy):** HSTS (1 year, `includeSubDomains`), CSP, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`, `Cross-Origin-Opener-Policy`; the `Server` header is removed. **API:** `Content-Security-Policy: default-src 'none'`, plus the same frame, nosniff, referrer and permissions headers. | R / M |
| Uploads | Size limits (avatar 2 MB, wall photo 5 MB, request 6 MB). The image is decoded and re-encoded server-side, which strips metadata and executable payloads, and only PNG or JPEG is stored. Storage keys are server-generated and paths can't leave the storage root. Files are private and served only through authorized endpoints. | R |
| URLs | Wishlist and product links must be `http(s)`. Notification links must be app-relative paths (enforced by a database constraint). E-mail links are built from `FRONTEND_BASE_URL`. | R |
| Error responses | A single `ApiError` shape. No stack traces or exception messages are sent to clients, and every error carries a request id. | R |
| Logs | Tokens in invitation paths are redacted. Passwords, tokens and message contents aren't logged. Caddy access logs are off because URLs carry tokens. | R |
| Actuator | The public side has only `/actuator/health`, as a bare status. Metrics and scheduled-task details are on a private port that the proxy never routes. | R |
| Audit | An append-only `audit_log` (enforced by a trigger) for privileged and sensitive actions, written in the same transaction as the action. | R |
| Database privileges | The application runs as `wishmas_app` (SELECT, INSERT, UPDATE, DELETE only). Migrations run as `wishmas_owner`. The superuser is never used by the app. | R |
| Containers | The backend runs as non-root on a JRE-only image. PostgreSQL and Redis are on a network with no internet route. Only Caddy publishes ports. | R |

## 2. Known limitations (accepted or open)

- **`style-src 'unsafe-inline'`** stays in the SPA's CSP. Motion and layout libraries set inline
  styles. Scripts remain strict.
- **External wishlist images** load from third-party HTTPS hosts (`img-src https:`). Those hosts see
  the viewer's IP address; the referrer is reduced to the origin. A server-side image proxy would
  remove this exposure but isn't implemented.
- **No multi-factor authentication** and no OAuth or SSO. Platform admins are protected by password
  and rate limits only. MFA for staff is recommended before a public launch.
- **A suspended user's open WebSocket** can still *receive* pushes until their access token expires
  (15 minutes or less); sending is blocked at once.
- **Access tokens can't be revoked** before they expire (15 minutes). Revocation applies to refresh
  tokens. The per-request active-account check covers suspension.
- **Event join-link tokens survive the sign-in detour in `sessionStorage`.** They stay at most 30
  minutes, in that tab only, and are read once. Script running on the page could read one in that
  window, but it grants only a request to join that event; the organizer's approval and the
  membership rules still apply.
- **No malware scanning** of uploads beyond decoding and re-encoding them.
- **Rate limits fail open** if Redis is down, which is logged as a warning. Availability was chosen
  over strictness.
- **Single-region, single-instance deployment.** See [PRODUCTION_DEPLOYMENT.md](PRODUCTION_DEPLOYMENT.md) §8.

## 3. Secrets

| Secret | Where | Notes |
|---|---|---|
| `JWT_SECRET` | env file | At least 256 bits, random. |
| `POSTGRES_ADMIN_PASSWORD` | env file | Operations only. |
| `WISHMAS_OWNER_PASSWORD`, `WISHMAS_APP_PASSWORD` | env file | Database roles. |
| `REDIS_PASSWORD` | env file | |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | env file | SMTP provider credentials. |
| Let's Encrypt account key, certificates | `caddy-data` volume | Created automatically. |

- No other credentials exist: there is no OAuth, no external object store and no encryption key.
- The production env file is `chmod 600`, git-ignored and never copied into images: `.dockerignore`
  excludes `.env*`, and the frontend bundle contains only `VITE_*` values, which aren't secret.
- No production default exists for any secret; a missing value stops compose or the backend.
- If you move to a secret manager (Docker secrets, Vault, a cloud KMS), inject the same variable
  names.

## 4. Rotating secrets

Rotate at least yearly, and immediately if a secret may have leaked or a person with access leaves.

| Secret | Procedure | Effect |
|---|---|---|
| `JWT_SECRET` | Replace the value and restart the backend. | All access tokens become invalid; users get a fresh one through the refresh cookie, which isn't affected. |
| Database role passwords | `docker compose ... exec postgres psql -U pgadmin -d wishmas -c "ALTER ROLE wishmas_app PASSWORD '<new>'"`, then update the env file and restart the backend. Same for `wishmas_owner`. | A brief reconnect. (The `WISHMAS_*` values are read by PostgreSQL only on first initialization, so changing the env file alone does nothing.) |
| `POSTGRES_ADMIN_PASSWORD` | `ALTER ROLE pgadmin PASSWORD '<new>'`, then update the env file. | None for users. |
| `REDIS_PASSWORD` | Update the env file, then `up -d redis backend`. | Rate-limit windows reset. |
| SMTP credentials | Rotate at the provider, update the env file and restart the backend. | Failed sends are retried by the outbox. |
| All sessions (incident) | `update refresh_tokens set revoked_at = now() where revoked_at is null;` together with a `JWT_SECRET` rotation. | Everyone must sign in again. |

Every rotation is a change to production: record who did it and when.

## 5. Incident basics

1. Suspend affected accounts from the admin area; this revokes their sessions.
2. Rotate secrets as in §4.
3. Use the audit log (admin area, Audit log) and the request ids in `ApiError` responses and logs to
   trace activity.
4. Take a backup before any repair, so evidence is preserved.

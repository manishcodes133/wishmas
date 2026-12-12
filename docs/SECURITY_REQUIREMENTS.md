# Wishmas — Security Requirements

Status: Phase 01. Section 2 lists what is implemented now; section 3 lists requirements that later
phases must satisfy before their features are considered complete.

## 1. Threat model summary

| Asset | Main threats |
|---|---|
| Secret Santa assignments | Disclosure to other participants or organizers before reveal; inference via timing, ids or error messages. |
| Anonymous chat identity | De-anonymization through API fields, WebSocket frames, logs or notifications. |
| Accounts | Credential stuffing, token theft, account takeover via reset flow. |
| Organization data | Cross-tenant access (IDOR) between organizations/events. |
| Invitations | Token guessing, reuse, forwarding to unintended recipients. |
| User content (wishlists, wall, chat) | XSS, abusive content, PII leakage. |

## 2. Implemented in Phase 01

| Control | Where |
|---|---|
| Deny-by-default authorization: only `/api/v1/system/**`, health/info, and API docs are public (GET) | `security/SecurityConfig` |
| Stateless sessions; HTTP Basic, form login, logout endpoint, request cache disabled | `SecurityConfig` |
| No default in-memory user / generated password | `WishmasBackendApplication` excludes `UserDetailsServiceAutoConfiguration` |
| CORS with an explicit origin allow-list (no wildcards), limited methods/headers | `SecurityConfig.corsConfigurationSource`, `CORS_ALLOWED_ORIGINS` |
| Security headers: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, cache-control on responses | Spring Security defaults + config |
| Uniform JSON 401/403 without internal detail | `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler` |
| No stack traces or SQL in responses; generic 500 message | `GlobalExceptionHandler`, `server.error.include-*=never` |
| Request-id sanitization (prevents log injection) | `RequestCorrelationFilter` |
| WebSocket handshake requires authentication | `/ws` falls under `anyRequest().authenticated()` |
| Secrets only from environment; `.env` git-ignored; prod profile has no secret defaults | `application*.yml`, `.gitignore`, `.env.example` |
| Local infrastructure bound to `127.0.0.1`; Redis password required | `docker-compose.yml` |
| Swagger/OpenAPI disabled in prod unless explicitly enabled | `application-prod.yml` |
| Actuator exposes only `health` and `info`; details hidden in prod | `application*.yml` |
| Frontend env validated; only `VITE_*` values reach the browser | `frontend/src/lib/env.ts` |

## 3. Requirements for later phases

### 3.1 Authentication (auth phase)
- Passwords hashed with BCrypt (cost ≥ 12) or Argon2id via `DelegatingPasswordEncoder`.
- Password policy: min 10 chars, checked against a common-password list; no composition rules.
- Access token: signed JWT, lifetime ≤ 15 minutes, includes `sub`, `iat`, `exp`, `jti`; signing key
  from environment/secret manager, rotated with `kid`.
- Refresh token: opaque random (≥ 256 bits), stored hashed, **rotated on every use** with reuse
  detection (reuse revokes the whole token family). Lifetime ≤ 30 days.
- Proposed transport: refresh token in `HttpOnly; Secure; SameSite=Strict` cookie scoped to
  `/api/v1/auth`, access token in memory only (never `localStorage`). Cookie-authenticated endpoints
  must have CSRF protection.
- Email verification and password reset tokens: single use, hashed, ≤ 1 h (reset) / 24 h (verify);
  responses must not reveal whether an email is registered.
- Logout revokes the refresh-token family.

### 3.2 Authorization
- Every service method touching an organization or event verifies membership/role server-side
  (`@PreAuthorize` or explicit permission service). Never trust IDs from the client alone.
- Resources the caller cannot access return **404**, not 403, to avoid leaking existence.
- Organization roles: OWNER, ADMIN, MEMBER; event-level organizer permissions derived from them.
- Privileged operations (role changes, draw/re-draw, reveal, moderation actions, deletions) write
  an `audit_log` row in the same transaction.

### 3.3 Secret Santa privacy
- Assignment endpoints return only the caller's own receiver. No API returns the full mapping
  before reveal — including to organizers and admins.
- Draw uses `SecureRandom`; draws are recorded (round, timestamp, actor) in the audit log, but the
  audit log never stores the mapping in readable form.
- Error messages and timings for "not your assignment" vs. "no assignment" must be identical.

### 3.4 Anonymous chat
- Messages carry `senderRole` (GIVER/RECEIVER), never user id, name, email or avatar of the giver.
- WebSocket: validate the access token on STOMP `CONNECT`; authorize every `SUBSCRIBE`/`SEND`
  against conversation membership via a `ChannelInterceptor`; reject unknown destinations.
- Notifications about chat messages must not reveal the giver.
- Logs record conversation id and role, not identities paired with message content.

### 3.5 Rate limiting (Redis-backed)
| Endpoint | Proposed limit |
|---|---|
| Login | 5 / min per account + 20 / min per IP |
| Register, forgot-password, resend verification | 3 / 15 min per email + per IP limit |
| Invitation create | 50 / hour per organization |
| Chat send | 30 / min per user |
| Refresh | 30 / min per token family |
Exceeding a limit returns `429 RATE_LIMITED` with `Retry-After`.

### 3.6 Input and content
- Bean Validation on every request DTO; size limits on all strings and collections.
- User content rendered as text by React (no `dangerouslySetInnerHTML`). If rich text is ever
  allowed, sanitize server-side with an allow-list.
- Wishlist URLs: allow `http`/`https` only; render with `rel="noopener noreferrer nofollow"`.
- File uploads (wall/avatars): size and MIME allow-list, stored outside the web root / object
  storage, served with `Content-Disposition` and no execution.
- Request body size limit configured at the server/proxy.

### 3.7 Transport and deployment
- HTTPS only in production with HSTS (`max-age ≥ 1 year`); TLS terminated at the proxy with
  `forward-headers-strategy=framework` (already set).
- Content-Security-Policy for the SPA (`default-src 'self'`; API origin in `connect-src`).
- Database and Redis not publicly reachable; least-privilege DB user (no superuser) in production.
- Dependency scanning (e.g. OWASP Dependency-Check / `npm audit`) in CI.
- Secrets in a secret manager in production; never in images or the repository.

### 3.8 Logging and audit
- Never log passwords, tokens, full email bodies, or assignment mappings.
- Audit log is append-only (no update/delete via the application) and retained per policy.
- Do not disable audit logging for privileged operations.

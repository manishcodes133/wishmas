# Wishmas — Authentication & Account Management (Phase 03)

Authentication identifies a **user**. It is independent of organization membership: a signed-in
user may belong to zero, one or many organizations (a later phase). Platform role is only `USER` or
`ADMIN`; `ADMIN` is granted directly in the database.

## 1. Design

| Concern | Decision |
|---|---|
| Passwords | `{bcrypt}` via Spring's `DelegatingPasswordEncoder`, cost 12. Min 10 chars, max 72 bytes (bcrypt limit), small common-password deny-list, no composition rules. |
| Access token | JWT (HS256), 15 min, zero clock skew. Claims: `iss=wishmas`, `sub` user id, `iat`, `exp`, `jti`, `sid` (session family), `roles`. Held **in memory only** by the SPA. |
| Refresh token | Opaque 256-bit random value, stored as SHA-256 hash. Rotated on every use. Session family expires after 7 days idle / 30 days absolute. |
| Refresh transport | Cookie `wishmas_refresh`: `HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth`, `Secure` in production (`AUTH_COOKIE_SECURE`). Never in JSON, never in localStorage. |
| Reuse detection | Presenting an already-rotated refresh token after a 10 s grace window revokes the whole family. Inside the window the request gets 401 but the family survives (multi-tab races). |
| Email tokens | `VERIFY_EMAIL` (24 h) and `RESET_PASSWORD` (1 h). Random, hashed at rest, single use (atomic consume), a new token replaces older unused ones. |
| Enumeration | Forgot-password and resend-verification always answer the same `202`. Login says "Invalid email or password" for every failure. **Registration returns 409 for an existing email** (required by the brief); it is rate limited. |
| Verified email | `@RequiresVerifiedEmail` + `VerifiedEmailInterceptor` check the database (not a token claim) and return `403 EMAIL_NOT_VERIFIED`. No event endpoints exist yet; a test probe covers it. |
| Logging | Tokens and addresses are never logged; the email event's `toString` is redacted. Covered by a test. |

### CSRF strategy

Only `POST /auth/refresh` and `POST /auth/logout` rely on a cookie. Everything else uses an
`Authorization: Bearer` header, which browsers never attach automatically. The cookie endpoints are
protected by three independent layers:

1. `SameSite=Strict` cookie.
2. A required custom header `X-Wishmas-Client: web` (forces a CORS preflight, which only allowed origins pass). Missing → `403`.
3. `Origin` allow-list check when an `Origin` header is present.

Limit: this assumes the SPA and API are same-site (or the API origin is the CORS-allowed frontend). Serving them on unrelated sites would require `SameSite=None` plus a CSRF token; not needed now.

### Rate limits (Redis fixed window; `429 RATE_LIMITED` + `Retry-After`)

Login 5/min per email, 20/min per IP · register / forgot / resend 3 per 15 min per email, 20 per IP · refresh 30/min per token hash · change-password 5/min per user. Identifiers are hashed. If Redis is down the limiter fails open (logged).

## 2. Endpoints

| Method | Path | Auth | Result |
|---|---|---|---|
| POST | `/api/v1/auth/register` | public | 201 profile; 409 duplicate; 400 validation |
| POST | `/api/v1/auth/verify-email` | public | 200; 400 `INVALID_TOKEN` / `TOKEN_EXPIRED` |
| POST | `/api/v1/auth/resend-verification` | public | 202 always |
| POST | `/api/v1/auth/login` | public | 200 `{accessToken, tokenType, expiresIn, user}` + refresh cookie; 401 `INVALID_CREDENTIALS` |
| POST | `/api/v1/auth/refresh` | cookie + `X-Wishmas-Client` | 200 new access token + rotated cookie; 401 |
| POST | `/api/v1/auth/logout` | cookie + `X-Wishmas-Client` | 204, family revoked, cookie cleared |
| POST | `/api/v1/auth/forgot-password` | public | 202 always |
| POST | `/api/v1/auth/reset-password/validate` | public | 204 / 400 |
| POST | `/api/v1/auth/reset-password` | public | 200; revokes all sessions |
| POST | `/api/v1/auth/change-password` | bearer | 200; revokes other sessions |
| GET / PATCH | `/api/v1/users/me` | bearer | profile / update name + display name |
| PUT | `/api/v1/users/me/preferences` | bearer | time zone, notification toggles |
| PUT / DELETE / GET | `/api/v1/users/me/avatar` | bearer | upload (PNG/JPEG ≤ 2 MB, re-encoded to 256×256 PNG) / remove / fetch |

New error codes: `INVALID_CREDENTIALS` (401), `INVALID_TOKEN` (400), `TOKEN_EXPIRED` (400), `EMAIL_NOT_VERIFIED` (403), `RATE_LIMITED` (429).

## 3. Database (migration `V2__auth_and_users.sql`)

`users` (unique lowercase email enforced by `ck_users_email_lowercase`), `user_avatars` (bytea, 1:1),
`auth_tokens`, `refresh_tokens`, plus `updated_at` triggers. V1 is untouched. Expired/consumed rows
are purged by `AuthCleanupJob`.

## 4. Frontend

Pages: `/signup`, `/login`, `/verify-email`, `/forgot-password`, `/reset-password`, `/app/settings` (profile).
`AuthProvider` restores the session on load through the refresh cookie; `RequireAuth` guards
`/app` (signed in) and `/admin` (platform staff, see PLATFORM_ADMIN.md); `?next=` return paths are
validated (`safeNextPath`). A join link's `#t=` fragment never goes into `next`: it is kept in this
tab's session storage across the sign-in and read once (`pendingFragment.ts`). The axios client refreshes once on a 401 (single-flight) and replays the request;
only a definitive 401/403 from refresh signs the user out.

## 5. Manual testing

Prerequisites: `.env` with `JWT_SECRET` (`openssl rand -base64 48`), then
`docker compose --profile mail up -d` (Postgres, Redis, Mailpit — UI at <http://localhost:8025>),
backend `./mvnw spring-boot:run` (port 8081), frontend `npm run dev` (port 5173).

1. **Register** — `/signup`, submit. Try a mismatched confirm, no terms, a 9-char password, `password123456` (common) → each is rejected. A valid form shows "Check your email".
2. **Duplicate** — register again with the same email (any letter case) → "account already exists" on the email field.
3. **Verify** — open the Mailpit message, click the link → success. Click it again → "invalid or already used". Unverified users see the banner on `/app` and get `403 EMAIL_NOT_VERIFIED` from protected participation endpoints.
4. **Resend** — banner → "Resend verification email"; Mailpit shows a new mail and the old link stops working.
5. **Login** — wrong password and unknown email give the identical message. Correct login lands on `/app`. DevTools → Application: no tokens in localStorage/sessionStorage; cookie `wishmas_refresh` is HttpOnly.
6. **Expiry/refresh** — reload the page: you stay signed in (silent refresh). To see token expiry, set `wishmas.auth.access-token-ttl` low and watch a request refresh transparently in the Network tab.
7. **Logout** — Profile menu → Sign out. `/app` now redirects to `/login?next=/app`. Replaying the old refresh cookie with curl returns 401.
8. **Forgot/reset** — `/forgot-password` with a real and an unknown email: identical confirmation. Use the Mailpit link, set a new password; the link works once; all sessions are signed out; old password fails, new one works.
9. **Protected routes** — signed out, open `/app`, `/admin` → redirected to login. Signed in as a normal user, `/admin` shows "no access".
10. **Profile** — `/app/settings`: change name/display name, preferences, upload a PNG/JPEG (a `.txt` renamed to `.png` is rejected), remove it, change password.
11. **CSRF header** (curl): `curl -i -X POST http://localhost:8081/api/v1/auth/refresh -b "wishmas_refresh=x"` → `403`; with `-H "X-Wishmas-Client: web"` → `401`.
12. **Rate limit** — six wrong logins for one email within a minute → `429` with `Retry-After`.

Automated: `cd backend && ./mvnw test` (77 tests, Testcontainers needs Docker) and `cd frontend && npm test`.

## 6. Known limitations

- Access tokens stay valid until expiry (≤ 15 min) after logout; only the refresh session is revoked.
- Rate limiter fails open if Redis is unavailable; client IP comes from `getRemoteAddr` (configure a trusted proxy before deploying behind one).
- Avatars are stored in the database (simple, transactional); move to object storage if volume grows.
- No change-email flow; terms/privacy pages do not exist yet (only the accepted version/time is recorded).
- Common-password list is small; consider a larger list or breached-password check later.
- Multi-tab refresh: a second tab racing the grace window may get one 401 and re-authenticate.
- `ADMIN` can only be granted via SQL.

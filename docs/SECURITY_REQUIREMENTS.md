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

## 2b. Implemented in Phase 03

BCrypt (cost 12) hashing, hashed single-use email tokens, short-lived in-memory access JWTs,
rotating HttpOnly refresh cookie with reuse detection, explicit CSRF layers for the cookie
endpoints, Redis rate limiting, generic recovery responses, verified-email guard, leak-tested
logs/responses. Details and limits: [AUTHENTICATION.md](AUTHENTICATION.md).

## 2c. Implemented in Phase 04

Tenant isolation and organization-level authorization: a single `OrganizationAccess` component decides
every organization operation from the token's user and the organization in the path; membership ids are
resolved inside that organization; private organizations answer 404 to outsiders; suspended memberships
and archived organizations grant no write access; the owner's membership cannot be changed through any
endpoint and the database refuses to commit an ownerless organization. Profile privacy: other members see
only name, username, bio and picture, and only when they share an active organization. Details and the
permission matrix: [ORGANIZATIONS.md](ORGANIZATIONS.md) §2–§3.

## 2d. Implemented in Phase 05: invitations

Invitation tokens are 256-bit random values stored only as SHA-256 hashes, single-use (row lock +
state re-check in one transaction), expiring (7 days by default), revocable and rotated on resend. A
link alone grants nothing: acceptance needs a signed-in, **verified** account whose e-mail is the
invited address. The inviter's authority is capped (owners: ADMIN/MEMBER, admins: MEMBER, nobody: OWNER)
and re-checked at acceptance. Create (100/hour/user), resend (60 s cooldown, 20/hour/user), accept
(20/min/user) and preview (60/min/IP) are rate limited; bulk requests are bounded (20). Raw tokens never
appear in logs (the exception handler redacts token paths) or API list responses; the public preview
returns only safe fields with a masked address, `Cache-Control: no-store`, and the page sends no referrer.
Operational rule: never enable DEBUG logging for Spring Security/Web in production (request URLs contain
the token). Details: [INVITATIONS.md](INVITATIONS.md) §3-§7.

## 2e. Implemented in Phase 06: events

Events are visible only to active members of their organization (outsiders `404`, suspended members
`403`); drafts only to owners/admins. Every event endpoint resolves the event, then authorizes against
that event's organization, so an event id never bypasses tenant checks. Only owners/admins create, edit
and drive the lifecycle; writes need an active organization. Status, organization, creator and slug
cannot be changed through the update endpoint (they are not part of the request), and status-dependent
locks are enforced on the server. Lifecycle actions lock the row and validate the transition server
side; early registration needs an explicit, recorded override; cancellation needs a reason, keeps the
event and is final; completed events are immutable. Dates are validated in the event's time zone
(DST-gap times rejected). Text fields reject control characters and angle brackets; cover images must
be `https://` links and are loaded with no referrer. Details: [EVENTS.md](EVENTS.md).

## 2f. Implemented in Phase 07: participants

Only active organization members can register; tenant checks go through the event's organization.
Capacity and state are checked under a row lock on the event (no overbooking or double registration)
and duplicates are impossible (unique constraint). Approval, rejection, removal and direct adds are
organizer-only; participants can only join, cancel/withdraw (where allowed) and mark onboarding. Join
links are 256-bit tokens stored as hashes, compared in constant time, rotated or disabled by
organizers, and carried in the URL fragment and request body (never a server URL). Participant lists
show names only; non-organizers see confirmed participants only, and only when confirmed themselves.
Every management action is logged in `event_participant_actions`.

## 2g. Implemented in Phase 08: wishlists

Wishlists are owner-only on the server (non-owners get 404 for wishlist ids); organizers see completion
only unless the owner opts in; the Santa's read path is a separate, authorization-free service that only
matching may call after checking the assignment. URLs are restricted to http(s) (images https) in the
API and in database CHECKs, and rendered with `noopener noreferrer nofollow`. Item counts and all text
lengths are bounded; no shop page is ever fetched.

## 2h. Implemented in Phase 09: matching

Draws use `SecureRandom`. No endpoint returns the mapping; organizers and owners see counts only. A
participant reads only their own recipient (`/matching/me`, `no-store`, fetched on explicit reveal).
Pairs are read only by package-private queries behind `AssignmentService`; audit rows and logs never
contain pairs. Execution locks the event row and is idempotent; rematch is owner-only with a mandatory
reason and keeps the superseded run. See [MATCHING.md](MATCHING.md) §5.

## 2i. Implemented in Phase 10: anonymous chat

The `/ws` handshake is public but origin-restricted; STOMP CONNECT requires a valid access token
(never in the URL), expired sessions are refused per frame, SUBSCRIBE is limited to the caller's own
user queues and SEND to `/app/**` with per-frame membership checks. REST and STOMP share one service
that returns 404 for anything but a current member. Santas appear only as per-conversation personas;
no response carries ids, e-mails or avatars. Messages are persisted before being pushed, are
duplicate-safe, length-limited, stripped of control/bidi characters and rate-limited; reports are
rate-limited and never expose identities. See [CHAT.md](CHAT.md).

## 2j. Implemented in Phase 11: gifts

Gift records are addressed only through the caller's own current assignment (no gift ids in URLs).
Recipients get a coarse stage until the event is revealed; organizers get aggregate counts; no other
API carries gift data. Wishlist items are never marked purchased. Product links are http(s) only (API
and DB CHECK); no payment or ordering exists. See [GIFTS.md](GIFTS.md) §4.

## 2k. Implemented in Phase 12: notifications

Notification endpoints only read and change the caller's own rows. Another user's id returns 404.

Notification texts never identify a Santa:
- Matching notifications have no names.
- Chat notifications from the Santa show the persona.

Stored links must be app-relative, enforced by a DB CHECK against open redirects.

E-mail:
- It is HTML-escaped.
- It is sent only to active users with a verified address.
- It is re-checked against preferences at send time.

Pushes go only to the owner's user queue, after commit.

Chat now honours the event's existing `allowAnonymousChat` setting. It was ignored before.

See [NOTIFICATIONS.md](NOTIFICATIONS.md) §8.

## 2l. Implemented in Phase 13: Christmas Wall

**Access:**
- The wall is limited to the event's approved participants and its organizers.
- Edits are author-only. Announcements, pinning, archiving and moderation are organizer-only.

**Anonymity:** anonymous content never returns an author, not even to organizers or in moderation, and
reporters are never shown.

**Stored XSS:**
- User content is plain text with control characters rejected, and it is rendered as text, never as HTML.
- Photos must be PNG or JPEG, judged by content. The limits are 5 MB and 4096 px, checked before decoding.
- Photos are re-encoded, which removes metadata.
- Photos are stored under server-generated keys outside public paths, protected against path traversal.
- Photos are served only through an access-checked endpoint with `nosniff`, a sandbox CSP and `no-store`.

**Abuse:** rate limits apply to posts, comments, likes and reports. Several reports hide an item automatically.

See [CHRISTMAS_WALL.md](CHRISTMAS_WALL.md) §2–3.

## 2m. Implemented in Phase 14: games and cards

**Access:**
- Activities are limited to the event's approved participants and organizers.
- Every activity is off by default.
- Configuration is organizer-only.

**Scoring and answers:**
- The server picks the questions, checks the answers and computes every score. No answer is sent before
  the question has been answered, and organizers' custom answers are visible to organizers only.
- One running attempt per person is enforced by the database, and positions are checked, so the same
  question can't be answered twice.
- Rate limits apply to answers, guesses and cards.

**Spin wheel:** it has no stakes, prizes or payments.

**Cards:**
- The recipient never receives the sender of an anonymous card, in the notification neither.
- Cards are plain text rendered as text.
- Scheduled delivery re-checks the event and both participations.

See [GAMES_AND_CARDS.md](GAMES_AND_CARDS.md) §2.

## 2n. Implemented in Phase 15: guessing and the reveal

**Before the reveal:**
- No response names a Santa.
- Guess responses and errors are the same whether the guess is right or wrong.
- The candidate list is never filtered by the caller's assignment.
- Correctness is not stored.

**After the reveal:**
- A caller receives only their own Santa, through `assignmentOfReceiver` for that caller.
- Statistics are counts only. No endpoint lists pairs, organizers included.

**Who can do what:**
- Only organizers configure or trigger the reveal, and only while the organization is active.
- Guessing requires an approved participant with a Santa in the current run.
- Self-guesses are rejected by the server and by a database CHECK.
- Guesses are rate-limited.

**Integrity:**
- The reveal runs in one transaction under the event row lock, so it is all or nothing.
- It is idempotent through the `event_reveals` primary key.
- Matching records are never modified.

See [REVEAL.md](REVEAL.md) §4.

## 2o. Implemented in Phase 16: platform administration, moderation and audit

**Platform roles:**
- Platform roles are separate from organization roles.
- They are checked from the database on every request, never trusted from the token.
- No API grants the first admin.
- A user can't change their own role or suspend themselves, and platform admins can't be suspended.

**Suspension:**
- Takes effect at once: refresh tokens are revoked, every REST request is refused, and STOMP
  CONNECT and SEND are refused.

**Moderation:**
- Shows metadata only by default.
- Reading reported text requires a justification and is audited. It shows only the reported item,
  never a conversation.
- Revealing the author of chat or anonymous content is admin-only, justified and audited.
- No platform endpoint exposes assignment mappings.

**Analytics:** counts only.

**Audit log:**
- Append-only, enforced by a database trigger.
- Written in the same transaction as the action.
- Details are allow-listed by type and clipped. Never recorded: secrets, tokens, e-mail addresses,
  message or wishlist contents, assignment pairs.

See [PLATFORM_ADMIN.md](PLATFORM_ADMIN.md).

## 2p. Implemented in Phase 18: production security and deployment

**Headers:**
- **API:** `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`, plus
  `Permissions-Policy` and HSTS (1 year, `includeSubDomains`, sent on HTTPS).
- **Edge (Caddy):** a strict CSP for the SPA (no inline or eval scripts; the theme script became a
  static file), HSTS, `X-Frame-Options`, `nosniff`, `Referrer-Policy`, `Permissions-Policy` and
  COOP, with an 8 MB request body limit.

**Actuator:**
- In production it moves to a private management port (8082), which serves health, info, metrics
  and the scheduled-task list.
- On the public port every actuator path except `health` and `info` is refused.
- The proxy forwards only `/actuator/health`, with no details.

**Least privilege:**
- PostgreSQL roles `wishmas_owner` (migrations via `FLYWAY_USER`) and `wishmas_app` (data only).
  Checked against all migrations: the app role cannot create, alter, drop or truncate.
- The backend container runs as non-root.
- The database and Redis sit on an internal network with no internet route.

**Secrets:**
- No production defaults.
- The env file template documents generation and rotation.

**Supply chain:** CI runs `npm audit` (failing on high severity), and Dependabot opens weekly update
pull requests for npm, Maven, Docker and Actions. Java CVE scanning (OWASP Dependency-Check) is
**open**.

**Data retention:** `NotificationRetentionJob`.

See [SECURITY.md](SECURITY.md), with its status table and accepted limitations.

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
| Invitation create | 100 / hour per user (counted per recipient), max 20 addresses per request, 500 pending per organization |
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

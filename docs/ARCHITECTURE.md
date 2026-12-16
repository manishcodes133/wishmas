# Wishmas — Architecture

Status: Phase 02 (design system). Last updated 2026-12-12.

## 1. Overview

Wishmas is an anonymous gifting and Secret Santa platform for organizations and private groups.
It is built as a **modular monolith**: one deployable Spring Boot backend whose code is split into
business modules with explicit boundaries, plus a React single-page application.

```
 Browser (React SPA)
   │  HTTPS  /api/v1/**  (REST, JSON)        /ws  (STOMP over WebSocket)
   ▼
 Spring Boot backend (single deployable, stateless)
   ├── security  ── filter chain, CORS, (later) JWT
   ├── business modules (auth … audit)
   └── common    ── errors, pagination, persistence base, correlation ids
   │                     │                       │
   ▼                     ▼                       ▼
 PostgreSQL           Redis                   SMTP
 (system of record,   (rate limits, token     (invitations,
  Flyway-managed)      denylist, caching,      reminders)
                       future WS relay)
```

## 2. Technology

| Layer | Choice | Version (Phase 01) |
|---|---|---|
| Backend runtime | Java | 21 (LTS) |
| Backend framework | Spring Boot (Web MVC, Security, Data JPA, Validation, Mail, WebSocket, Actuator) | 4.2.0 |
| API docs | springdoc-openapi | 3.2.1 |
| Database | PostgreSQL | 17 |
| Migrations | Flyway | 12.x (Boot-managed) |
| Cache / coordination | Redis | 7.4 |
| Frontend | React + TypeScript + Vite | 19 / 7.0 / 8 |
| Styling | Tailwind CSS | 4 |
| Data fetching | TanStack Query + Axios | 5 / 1 |
| Forms | React Hook Form + Zod | 7 / 4 |
| Routing | React Router | 8 |
| Motion / icons | Framer Motion / Lucide React | 15 / 1 |
| Tests | JUnit 5 + Testcontainers; Vitest + Testing Library | |

## 3. Repository layout

```
wishmas/
  backend/            Spring Boot application (Maven wrapper included)
  frontend/           React + Vite application
  docs/               Product and engineering documentation
  infrastructure/     Deployment assets (to be added when a target platform is chosen)
  scripts/            Developer scripts (verify.sh)
  docker-compose.yml  Local PostgreSQL + Redis (+ optional Mailpit)
  .env.example        Template for the git-ignored .env
```

## 4. Backend modules

Package root: `com.wishmas`. Each module is a top-level package. Phase 01 creates every package
with a `package-info.java` describing its responsibility; only `common`, `config` and `security`
contain code.

| Package | Responsibility |
|---|---|
| `common` | API error/page envelopes, exception hierarchy, global handler, `BaseEntity`, request correlation, system endpoint. Depends on no business module. |
| `config` | Typed properties (`wishmas.*`), JPA auditing + `Clock`, OpenAPI, WebSocket broker. |
| `security` | Filter chain, CORS, JSON 401/403. Auth phase adds JWT filter and principal model. |
| `auth` | Registration, login, verification, password reset, access + refresh tokens. |
| `users` | Accounts and profiles. |
| `organizations` | Organizations and their settings. |
| `memberships` | User ↔ organization membership and org roles. |
| `invitations` | Invitation tokens for organizations/events. |
| `events` | Event lifecycle, schedule, budget, rules. |
| `participants` | Event participation and exclusions. |
| `wishlists` | Wishlists and items. |
| `matching` | Secret Santa draw and assignment privacy. |
| `chat` | Anonymous giver/receiver chat (REST + STOMP). |
| `gifts` | Gift status tracking. |
| `notifications` | In-app/email notifications and preferences. |
| `reminders` | Scheduled reminder jobs. |
| `announcements` | Organizer announcements. |
| `christmaswall` | Event social wall (PRD name "christmas-wall"; Java packages cannot contain `-`). |
| `games` | Festive mini-games. |
| `reveal` | Reveal ceremony. |
| `moderation` | Reports and enforcement. |
| `analytics` | Aggregated organizer statistics. |
| `audit` | Append-only audit trail. |

### 4.1 Internal module structure (convention for later phases)

Flat per module, split into sub-packages only once a module grows large:

```
com.wishmas.events/
  EventController.java        REST endpoints (DTOs in/out only)
  EventService.java           transactions, authorization checks, business rules
  EventRepository.java        Spring Data JPA
  Event.java                  JPA entity (package-private where possible)
  dto/                        request/response records + mappers
  EventPermissions.java       authorization helpers (if non-trivial)
```

### 4.2 Module dependency rules

1. Controllers call only their own module's services.
2. A module uses another module only through that module's **public service API** (never its
   repository or entities).
3. No cycles. Expected direction: `auth → users`; `memberships → organizations, users`;
   `events → organizations, memberships`; `participants → events`; `wishlists, matching, chat,
   gifts, reveal → participants`; `notifications, reminders, audit, analytics` are consumed via
   services or Spring application events.
4. Cross-module side effects (send email after invitation, write audit row) use Spring
   `ApplicationEvent`s published inside the transaction and handled `@TransactionalEventListener
   (AFTER_COMMIT)` where delivery must not roll back business data.

These rules can later be enforced with ArchUnit or Spring Modulith tests.

### 4.3 Organizations and memberships (Phase 04)

`memberships` holds only the data model (entity, repository, role/status enums) and depends on nothing;
`organizations` holds the services, authorization (`OrganizationAccess`) and controllers and depends on
`memberships`; `users` reads `memberships` only for the "shares an organization" privacy check. The
dependency therefore runs one way, with no package cycle. See [ORGANIZATIONS.md](ORGANIZATIONS.md).

### 4.4 Invitations (Phase 05)

`invitations` depends on `organizations` (access rules), `memberships` (creating the membership) and
`users`, never the reverse. Invitation e-mail is an after-commit event handled off the request thread,
with the delivery outcome stored on the invitation. Frontend: `features/invitations` (management page,
invite dialog, public acceptance page). See [INVITATIONS.md](INVITATIONS.md).

### 4.5 Events (Phase 06)

`events` depends on `organizations` (access rules, `Slugs`) and `users` (display names), never the
reverse. Status changes go only through `EventLifecycle` (transition table, row lock, history row);
`EventService` handles create/read/update/dashboard and never sets a status. `EventScheduler` opens and
closes registration with guarded single-statement SQL, so it is idempotent and safe with several
instances. Frontend: `features/events` (list tab, creation wizard, event frame with overview, dashboard
and settings). See [EVENTS.md](EVENTS.md).

### 4.6 Participants (Phase 07)

`participants` depends on `events` (`EventAccess`, `EventRepository`), `memberships` and `users`;
`events` reads participant counts with plain SQL so it does not depend back. Registration changes lock
the event row to serialize capacity checks. See [PARTICIPANTS.md](PARTICIPANTS.md).

### 4.7 Wishlists (Phase 08)

`wishlists` depends on `events`, `participants` and `users`. `WishlistService` serves only the owner;
`RecipientWishlistService` is the read-only entry point for the matching module. See
[WISHLISTS.md](WISHLISTS.md).

### 4.8 Matching (Phase 09)

`matching` depends on `events` (`EventLifecycle.transition`), `participants`, `memberships`, `users` and
`wishlists` (`RecipientWishlistService`). `MatchingEngine` is a pure algorithm; `MatchingStore` holds the
SQL; `AssignmentService` is the only public read path for pairs, used by later modules (chat, gifts,
reveal). See [MATCHING.md](MATCHING.md).

### 4.9 Anonymous chat (Phase 10)

`chat` depends on `events`, `participants`, `users` and `matching` (`AssignmentService` only). REST for
history and commands; STOMP over `/ws` for real-time delivery, authenticated on CONNECT by
`security/StompAuthChannelInterceptor`, with pushes only to the members' user queues after commit
(`ChatBroadcaster`). See [CHAT.md](CHAT.md).

### 4.10 Gifts (Phase 11)

`gifts` depends on `events`, `participants`, `users`, `matching` (`AssignmentService.assignmentOfGiver/
assignmentOfReceiver`) and `wishlists` (`RecipientWishlistService`, `WishlistService.checkedUrl`). JPA
entity `Gift`; organizer progress is one aggregate SQL query. See [GIFTS.md](GIFTS.md).

### 4.11 Notifications and reminders (Phase 12)

`notifications` is a sink module. `participants`, `matching`, `chat`, `events` (lifecycle) and `invitations`
call its public `Notifier` inside their own transaction, so a notification exists only if the change commits.
E-mail goes through an outbox table (`notification_deliveries`) that the `EmailDeliveryWorker` drains.
Reminders are planned and claimed by `ReminderEngine`.
Both jobs claim work with `SKIP LOCKED` leases, so they are safe with several instances.
Live updates are pushed after commit to `/user/queue/notifications`. See [NOTIFICATIONS.md](NOTIFICATIONS.md).

### 4.12 Christmas Wall and announcements (Phase 13)

`christmaswall` depends on:
- `events` (`EventAccess`, the wall flags on `Event`)
- `participants` (approved participants)
- `notifications` (`Notifier.announcement/wallComment/wallReported`)
- `common/storage` (`ObjectStorage`)

Its SQL lives in `WallStore`, using JDBC and keyset cursors. Announcements are wall posts of type ANNOUNCEMENT.
Photos are re-encoded by `WallImageProcessor` and stored through `ObjectStorage`. The default is
`LocalObjectStorage`, a private directory. See [CHRISTMAS_WALL.md](CHRISTMAS_WALL.md).

### 4.13 Games and greeting cards (Phase 14)

`games` depends on `events` and `participants`. `ActivityAccess` holds the per-event activity settings in
`event_activities` and the access checks; `GameCatalog` holds the built-in content. There is one service
per game, and all scoring is done on the server.

`cards` reuses `ActivityAccess` and notifies through `Notifier.greetingCard`. Scheduled cards are delivered
by `CardDeliveryJob`, which uses `SKIP LOCKED`.

See [GAMES_AND_CARDS.md](GAMES_AND_CARDS.md).

### 4.14 Guess Your Santa and the reveal (Phase 15)

`reveal` depends on `events`, `matching` (`AssignmentService`), `participants` and `notifications`.
- `RevealService` handles guesses, the settings and the reveal engine. The engine runs in one
  transaction under the event row lock and drives `EventLifecycle.transition` from ACTIVE to
  REVEAL_PENDING to COMPLETED. The `event_reveals` primary key is its idempotency key.
- `RevealScheduler` runs the time-driven moves: the automatic reveal, closing guesses, and archiving.
- `RevealPolicy` is the only part other modules read. `chat` and `gifts` use it to decide what stays
  writable after the reveal, and whether the chat shows real names.

See [REVEAL.md](REVEAL.md).

### 4.15 Platform administration, moderation, analytics and audit (Phase 16)

**Platform authorization** is separate from organization roles. `security.PlatformAccess` checks
`users.platform_role` (`PLATFORM_MODERATOR` or `PLATFORM_ADMIN`) from the database on every call.
`ActiveAccountInterceptor` rejects every request from a suspended account.

**Modules:**
- **`audit`:** `AuditLog` writes append-only rows inside the action's transaction, and `AuditReader`
  serves the viewer. Organizations, members, invitations, events, matching, the reveal, admin
  actions and moderation all record their sensitive actions there.
- **`admin`:** users, organizations, events and the overview. `AccountSuspension` is shared with
  moderation.
- **`moderation`:** a queue over the existing report tables plus `moderation_reviews` and
  `moderation_notes`. Reported content and author identity require a justification and are audited.
- **`analytics`:** organization and platform aggregates, counts only.

See [PLATFORM_ADMIN.md](PLATFORM_ADMIN.md).

## 5. Cross-cutting decisions

| Topic | Decision | Rationale |
|---|---|---|
| Architecture | Modular monolith | Mandated; one deployable keeps transactions simple (e.g. matching). |
| API prefix | `/api/v1` | Mandated; versioned from day one. |
| Success responses | **Not wrapped** — resource as-is, collections as `PageResponse` | Avoids `data.data` noise; HTTP status already conveys success. |
| Error responses | Single `ApiError` shape with stable `code` | Clients branch on `code`, show `message`. See API_SPECIFICATION.md. |
| Problem Details (RFC 9457) | Disabled in favour of `ApiError` | One error format everywhere, including security filter errors. |
| IDs | UUID v7 generated by Hibernate | Non-guessable, no enumeration, index-friendly ordering. |
| Schema ownership | Flyway only; `ddl-auto=validate` | Mandated; Hibernate checks entities against the real schema at boot. |
| Open-in-view | Disabled | Prevents lazy loading in controllers / hidden N+1 queries. |
| Sessions | Stateless | Horizontal scaling; tokens arrive in the auth phase. |
| Default security | Deny-by-default | New endpoints are private unless explicitly opened. |
| Correlation | `X-Request-Id` in/out, MDC, in every `ApiError` | Traceable support requests. |
| Time | Injected UTC `Clock`; `timestamptz` columns | Deterministic tests; no time-zone bugs. |
| Threads | Java 21 virtual threads enabled | Cheap blocking I/O for mail/DB. |
| Logging | Pattern with request id (dev); ECS JSON (prod) | Human-friendly locally, machine-parsable in production. |
| WebSocket | STOMP, simple in-memory broker, `/ws` requires auth | Sufficient for one instance; move to a broker relay before scaling out. |
| Timeouts | DB pool 10 s, JDBC/JPA query 15 s, transaction 30 s, Redis 2 s, SMTP 5 s, browser API 15 s, shutdown 20 s | Nothing waits indefinitely; jobs claim work in short transactions and send mail outside them. |
| Retries | Browser: queries retry transient failures twice, never a 4xx, never a mutation. Server: e-mail outbox retries with backoff; auth/invitation mail is sent after commit and can be re-requested | A non-idempotent operation is never repeated automatically. |
| Idempotency | Unique constraints + row locks on critical writes (join, matching run, reveal, invitation acceptance); reveal and lifecycle jobs re-check state | A double submit or a second instance cannot apply an operation twice. |
| Degradation | Rate limiter fails open (logged) if Redis is down; mail health does not affect readiness | A cache outage does not take the product down. |

### 5.1 Why Redis is included

Redis is in the stack because several mandated requirements need state shared across backend
instances: rate limiting of sensitive endpoints (login, invitation, password reset), refresh-token
revocation/denylist, short-lived caches, distributed locks for scheduled jobs (reminders, reveal),
and, later, a WebSocket presence/relay. Phase 01 only connects to it and reports its health.

### 5.2 Mail

Spring Mail is configured from environment variables. For local development an optional
**Mailpit** container (`docker compose --profile mail up -d`) catches all outgoing mail. It is behind
a profile so the default stack stays PostgreSQL + Redis only. The mail health indicator is disabled
so an SMTP outage does not make the whole service report DOWN.

## 6. Frontend architecture

```
frontend/src/
  app/         App root, providers (MotionConfig, QueryClient, Toasts), QueryClient factory
  components/  Reusable, feature-agnostic UI — see docs/DESIGN_SYSTEM.md
               ui/ forms/ overlay/ navigation/ feedback/ layout/ motion/ festive/ brand/
  features/    One folder per business feature: api.ts, hooks.ts, components/, pages
               (landing, auth, organizations, events, participants, wishlists, matching, chat,
               gifts, notifications, wall, games, cards, reveal, admin, system, design-system)
  hooks/       Generic hooks (useDocumentTitle)
  layouts/     PublicLayout, AppShell + Participant/Admin layouts,
               navigation.ts (single source for every menu)
  lib/         Framework glue: env validation, form helpers, cn()
  routes/      Route table, 404 and route error pages
  services/    apiClient (Axios instance + error normalization)
  stores/      Client-only global state (empty; add only if TanStack Query is insufficient)
  types/       Types shared with the backend contract
  utils/       Pure helpers (formatting)
```

Rules:
- Components never call `apiClient` directly; they use feature hooks (`useX`) that wrap
  feature `api.ts` functions in TanStack Query.
- Every backend failure becomes an `ApiClientError` (`status`, `code`, `message`, `fieldErrors`,
  `requestId`). Query retries skip 4xx.
- Forms use `useZodForm(schema)`; backend field errors are mapped with `applyServerFieldErrors`.
- Server state lives in TanStack Query; there is no global client store yet.
- Styling uses design tokens only (Tailwind defaults are reset); see docs/DESIGN_SYSTEM.md.
- In development the Vite server proxies `/api`, `/actuator`, `/ws` to the backend (same origin, no
  CORS). In production `VITE_API_BASE_URL` points to the API origin, or a reverse proxy serves both.
- Production bundles split vendor code into `vendor-react`, `vendor-data`, `vendor-motion` chunks;
  the platform admin pages and the design-system page are lazy-loaded route chunks.

## 7. Configuration and environments

| Profile | Use | Notes |
|---|---|---|
| `dev` (default) | Local | Imports root `.env`; DEBUG logging for `com.wishmas`; health details shown. |
| `test` | Automated tests | Testcontainers PostgreSQL + Redis; ignores `.env`. |
| `prod` | Deployment | No defaults for secrets (fails fast if missing); ECS JSON logs; Swagger off unless `API_DOCS_ENABLED=true`; health details hidden; actuator on the private management port 8082 (probes, metrics, scheduled tasks); Flyway as the schema owner, the app as a data-only role. |

All environment variables are listed in `.env.example` and `frontend/.env.example`, and documented in
[ENVIRONMENT_VARIABLES.md](ENVIRONMENT_VARIABLES.md). The production topology (Caddy edge, backend,
PostgreSQL, Redis on one host) is described in [PRODUCTION_DEPLOYMENT.md](PRODUCTION_DEPLOYMENT.md).

## 8. Open questions / ambiguities

1. **No product requirements document yet.** `docs/PROD.md` was renamed to `docs/PRD.md` before
   Phase 02, but its content is still the global development instructions, not product
   requirements. Phases 01–02 were built from the product context in the phase briefs.
   *Proposal:* add the actual product requirements (roles, event lifecycle, matching constraints,
   reveal rules, wall/games scope) to `docs/PRD.md`, or a separate file referenced from it.
2. **Refresh-token transport** (HttpOnly cookie vs. body) is undecided; it affects CSRF settings.
   *Proposal:* HttpOnly, Secure, SameSite=Strict cookie scoped to `/api/v1/auth/refresh`, with
   CSRF protection on that endpoint. See SECURITY_REQUIREMENTS.md.
3. **Deployment target** is unknown, so `infrastructure/` contains only a README.

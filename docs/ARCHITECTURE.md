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
               (landing, participant, organizer, admin, shell, system, design-system)
  hooks/       Generic hooks (useDocumentTitle)
  layouts/     PublicLayout, AppShell + Participant/Organizer/Admin/EventManagement layouts,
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
  feature routes should be lazy-loaded as they are added.

## 7. Configuration and environments

| Profile | Use | Notes |
|---|---|---|
| `dev` (default) | Local | Imports root `.env`; DEBUG logging for `com.wishmas`; health details shown. |
| `test` | Automated tests | Testcontainers PostgreSQL + Redis; ignores `.env`. |
| `prod` | Deployment | No defaults for secrets (fails fast if missing); ECS JSON logs; Swagger off unless `API_DOCS_ENABLED=true`; health details hidden. |

All environment variables are listed in `.env.example` and `frontend/.env.example`.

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

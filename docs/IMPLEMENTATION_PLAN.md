# Wishmas — Implementation Plan

Each phase follows the workflow in `docs/PRD.md` §7 and ends with a completion report. Only the
requested phase is implemented at a time. Phase boundaries after 02 are a proposal and should be
confirmed once product requirements are added to `docs/PRD.md`.

| Phase | Scope | Depends on | Status |
|---|---|---|---|
| 01 | Architecture & foundation: repo structure, Spring Boot + React skeletons, PostgreSQL/Flyway, Redis, Docker Compose, error/response conventions, health, Swagger, CORS, logging, docs | — | **Done** (2026-12-12) |
| 02 | UI/UX design system: tokens, typography, reusable components, public/participant/organizer/admin layouts, landing page, motion, component docs | 01 | **Done** (2026-12-12) |
| 03 | Authentication & users: registration, email verification, login, JWT access + rotating refresh tokens, password reset, profile, rate limiting, auth UI | 01 | Planned |
| 04 | Organizations, memberships & invitations: org CRUD, roles, invite by email/link, acceptance flow, org switcher UI, audit log foundation | 03 | Planned |
| 05 | Events & participants: event lifecycle state machine, schedule/budget/rules, join/leave, exclusions, organizer dashboard | 04 | Planned |
| 06 | Wishlists: items CRUD, ordering, visibility to assigned giver | 05 | Planned |
| 07 | Matching: constraint-satisfying random draw, re-draw rules, "my assignment" view, privacy tests | 05, 06 | Planned |
| 08 | Anonymous chat: conversations per assignment, REST history, STOMP real-time with authenticated CONNECT and per-destination authorization | 07 | Planned |
| 09 | Gifts & reveal: gift status tracking, reveal ceremony (scheduled/manual) | 07 | Planned |
| 10 | Notifications & reminders: in-app + email notifications, preferences, scheduled reminders with distributed locking | 04–09 | Planned |
| 11 | Announcements & Christmas Wall: organizer announcements, wall posts/reactions, media upload | 05 | Planned |
| 12 | Games | 05 | Planned |
| 13 | Moderation: reporting, review queue, enforcement | 08, 11 | Planned |
| 14 | Analytics & audit UI: organizer statistics, audit log viewer | 04–13 | Planned |
| 15 | Hardening & release: CSP/HSTS, performance (N+1 checks, indexes), accessibility audit, CI/CD, deployment manifests in `infrastructure/` | all | Planned |

## Definition of done (every phase)
- Backend endpoints validated, authorized server-side, documented in OpenAPI.
- Flyway migration(s) added; none of the existing ones modified.
- Integration tests against Testcontainers PostgreSQL/Redis; frontend tests for new components/hooks.
- `scripts/verify.sh` passes (backend `mvnw verify`, frontend typecheck, lint, test, build).
- Loading, error, empty and success states in the UI; keyboard accessible.
- Docs updated (ARCHITECTURE, DATABASE_DESIGN, API_SPECIFICATION, SECURITY_REQUIREMENTS as applicable).
- Completion report with actual test results and pending items.

## Follow-ups carried forward
- Add the real product requirements to `docs/PRD.md` (it currently holds only development instructions) and reconcile the plan above.
- Phase 02 (design system) inserted before authentication at the request of the phase brief; later phases renumbered.
- Decide refresh-token transport (proposal in SECURITY_REQUIREMENTS.md §3.1).
- Choose deployment target; then add Dockerfiles and manifests to `infrastructure/`.
- Initialize git (the directory is not yet a repository).

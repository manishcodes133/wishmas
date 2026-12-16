# Wishmas — Implementation Plan

Each phase follows the workflow in `docs/PRD.md` §7 and ends with a completion report. Only the
requested phase is implemented at a time. Phase boundaries after 02 are a proposal and should be
confirmed once product requirements are added to `docs/PRD.md`.

| Phase | Scope | Depends on | Status |
|---|---|---|---|
| 01 | Architecture & foundation: repo structure, Spring Boot + React skeletons, PostgreSQL/Flyway, Redis, Docker Compose, error/response conventions, health, Swagger, CORS, logging, docs | — | **Done** (2026-12-12) |
| 02 | UI/UX design system: tokens, typography, reusable components, public/participant/organizer/admin layouts, landing page, motion, component docs | 01 | **Done** (2026-12-12) |
| 03 | Authentication & users: registration, email verification, login, JWT access + rotating refresh tokens, password reset, profile, rate limiting, auth UI | 01 | Implemented (see AUTHENTICATION.md) |
| 04 | Profiles, organizations & private groups: extended profile, org CRUD, memberships, OWNER/ADMIN/MEMBER roles, member management, org switcher UI (see ORGANIZATIONS.md). Invitations, ownership transfer and the audit log were **not** part of this phase and move to the next one | 03 | **Implemented** (2026-12-13) |
| 05 (invitations) | Invitations & onboarding: e-mail and shareable-link invitations, accept/decline, resend/revoke, hashed single-use tokens, rate limits (see INVITATIONS.md). This is the invitation half of the originally planned "organizations, memberships & invitations" phase; the event rows below keep their original numbers and follow it | 04 | **Implemented** (2026-12-13) |
| 06 (events) | Christmas event creation & management: event types, budget, registration window, schedule with time zones, explicit lifecycle (publish, open/close registration, cancel), scheduler, dashboard (see EVENTS.md). Participant join/leave and exclusions remain in the participants work | 04, 05 | **Implemented** (2026-12-13) |
| 08 (wishlists) | Event wishlists with product links, priorities, ordering, completion; privacy foundation for matching (see WISHLISTS.md) | 07 | **Implemented** (2026-12-13) |
| 07 (participants) | Participant registration & onboarding: join (self/link/organizer), approval, capacity, leave/remove, my events (see PARTICIPANTS.md). Exclusions move to matching | 06 (events) | **Implemented** (2026-12-13) |
| 09 (matching) | Configuration, exclusions, readiness/dry run, secure random draw, idempotent execution, owner-only rematch with audit, "My Secret Santa" view (see MATCHING.md) | 07, 08 | **Implemented** (2026-12-13) |
| 10 (chat) | Anonymous chat: conversations per assignment, personas, REST history, STOMP real-time with authenticated CONNECT and per-destination authorization, read receipts, pause, reports (see CHAT.md) | 09 (matching) | **Implemented** (2026-12-13) |
| 11 (gifts) | Gift preparation per assignment: wishlist item or custom gift, estimated price with budget warnings, statuses to exchanged, recipient stage view and receipt confirmation, organizer aggregates (see GIFTS.md). The reveal is Phase 15 | 09 (matching) | **Implemented** (2026-12-13) |
| 12 (notifications) | Notifications & reminders: in-app center and bell with live push, e-mail outbox with retries, preferences (channels, categories, reminder frequency), reminder engine with SKIP LOCKED leases (see NOTIFICATIONS.md) | 07–11 | **Implemented** (2026-12-14) |
| 13 (wall) | Christmas Wall & announcements: event feed with text/photo posts, comments, likes, optional anonymity, organizer announcements (pin/archive, notifications), reports with auto-hide and organizer review, storage abstraction for re-encoded photos (see CHRISTMAS_WALL.md) | 07, 12 | **Implemented** (2026-12-14) |
| 14 (games) | Christmas games & greeting cards: per-event optional activities (trivia with organizer questions, emoji guessing, daily challenge, non-monetary spin wheel), server-side scoring, leaderboards, cards with anonymous/scheduled delivery (see GAMES_AND_CARDS.md) | 07, 12 | **Implemented** (2026-12-14) |
| 15 (reveal) | Guess Your Santa and the final reveal: configurable guesses with deadline, scheduled or manual reveal in the event time zone, transactional idempotent reveal engine (ACTIVE → REVEAL_PENDING → COMPLETED), own-giver-only reveal, post-reveal chat/gift/archive settings, countdown, reveal animation and completion page (see REVEAL.md) | 09–12 | **Implemented** (2026-12-15) |
| 16 (admin) | Platform administration, moderation & analytics: separate platform roles (moderator/admin), user/org/event administration with immediate suspension, moderation queue over chat/wall/user reports with notes, resolutions and justified, audited content access, append-only audit log + viewer, organization and platform aggregate analytics (see PLATFORM_ADMIN.md) | 03–15 | **Implemented** (2026-12-15) |
| 17 (integration) | Integration & production quality: placeholder routes replaced (participant home with real events, Wishlist/Messages/Gifts shortcuts, `/join` link page), retired `/organizer` area with redirects, join-link token kept across sign-in, query/transaction/Redis/shutdown timeouts, single-scan platform trend query, lazy admin chunks, unused font dependency removed | 01–16 | **Implemented** (2026-12-15) |
| 18 (release) | Production security & deployment: Dockerfiles, Caddy edge (HTTPS, CSP/HSTS, proxy), production compose with private networks, PostgreSQL owner/app role split, private management port with metrics and scheduled-task visibility, notification retention, backup/restore scripts, CI build gate + Dependabot, production docs (PRODUCTION_DEPLOYMENT, ENVIRONMENT_VARIABLES, BACKUP_AND_RESTORE, SECURITY, OPERATIONS, RELEASE_CHECKLIST). Accessibility audit and Java CVE scanning remain open | all | **Implemented** (2026-12-15), not yet deployed |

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

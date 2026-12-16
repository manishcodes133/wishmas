# Wishmas — Christmas Events (Phase 06)

Owners and admins of an organization create and run Christmas events: Secret Santa, gift exchanges,
celebrations or custom events. This phase covers creating, configuring, publishing, opening and
closing registration, cancelling, and an overview dashboard. Participant sign-up, wishlists, matching,
chat and reveal come in later phases; the settings for them are stored now but not used yet.

## 1. Roles and visibility

| Who | Can |
| --- | --- |
| Organization **owner / admin** ("organizer") | create, edit, publish, open/close registration, cancel; see drafts, publish checklist and history |
| Active **member** | see published events (list, details, dashboard), read-only |
| Suspended member | nothing: `403` |
| Anyone else | nothing: `404` (the event's existence is not revealed) |

There is no separate event-organizer table: organizers are the organization's owners and admins
(`OrganizationAccess`). Drafts return `404` to members. Every write needs an `ACTIVE` organization
(`422` when archived or suspended). Each event endpoint loads the event first, then checks the caller
against **the event's own organization**. Knowing an event id gives no access.

## 2. Data model (`V5__events.sql`)

- **`events`**
  - Key fields: id, organization, creator, name, slug, description, type, cover link, custom message,
    IANA `time_zone`, `status`, `version`.
  - Budget: `has_budget_limit`, min, max, ISO currency.
  - Registration: opening/closing time, participant limit, minimum participants, self sign-up,
    organizer approval, late registration, member withdrawal.
  - Schedule: matching, gift purchase deadline, gift exchange, reveal.
  - Participation: wishlist required, anonymous chat, wishlist changes after matching.
  - Christmas Wall (Phase 13, `V12`): `wall_enabled` and `allow_anonymous_wall_posts`. Both stay editable
    until the event ends. See [CHRISTMAS_WALL.md](CHRISTMAS_WALL.md).
  - Publish and cancel details.
- **`event_status_changes`**
  - Every status change: from, to, actor (null means automatic), reason, early-open override flag, time.
  - Append-only history. Rows are never updated or deleted.

The database enforces the rules as well as the code:
- Slug unique per organization.
- Name, slug, type and status formats.
- Budget consistency: no budget means no amounts or currency; otherwise 0 ≤ min ≤ max ≤ 1,000,000 and a
  3-letter currency.
- Participant limit ≥ minimum ≥ 2.
- Registration closes after it opens; the reveal is on or after the exchange.
- `CANCELLED` exactly when the cancelled time and reason are set.
- Published events have `published_at`.

Partial indexes serve the scheduler: opening time `WHERE status='UPCOMING'`, closing time
`WHERE status='REGISTRATION_OPEN'`.

**Fields left out on purpose:**
- `is_public` and `allow_invitation_links`. Events are visible to the organization's members only, and
  event-level invitations are not part of this phase.
- Participants were added in Phase 07 ([PARTICIPANTS.md](PARTICIPANTS.md)); `participantCount` is the
  number of approved participants.

## 3. Dates and time zones

- The client sends local date-times (`2026-12-24T18:30:00`) and an IANA `timeZone`.
- The server converts them strictly to instants (`timestamptz`):
  - A time that does not exist in that zone (inside a daylight-saving gap) is rejected for that field.
  - It is never silently shifted.
- Responses carry both the instants and `localTimes`, the values as typed, for editing.
- Every date rule and every "is it in the future" check compares instants.

**Order rules** (one error per field):
1. Registration closes after it opens.
2. Matching is on or after the close.
3. The purchase deadline is between matching and the exchange.
4. The exchange is after the close and on or after matching.
5. The reveal is on or after the exchange and after matching.

## 4. Lifecycle

Normal path:
`DRAFT → UPCOMING → REGISTRATION_OPEN → REGISTRATION_CLOSED → MATCHING → ACTIVE → REVEAL_PENDING → COMPLETED`.

- `CANCELLED` can be reached from any non-terminal status.
- `COMPLETED` and `CANCELLED` are terminal.
- `EventLifecycle` holds the only transition table. Every change locks the event row, re-checks it and
  writes a history row.
- The generic update endpoint never changes the status.

| Action | Endpoint | Rules |
| --- | --- | --- |
| Publish | `POST /events/{id}/publish` | DRAFT only. Needs opening, closing and exchange dates, with closing and exchange in the future. If the opening time has already passed, the event goes straight to REGISTRATION_OPEN (recorded as automatic). |
| Open registration | `POST /events/{id}/registration/open?override=` | UPCOMING only. The closing time must not have passed. Opening before the scheduled time needs `override=true`, which is recorded (`override_used`). |
| Close registration | `POST /events/{id}/registration/close` | REGISTRATION_OPEN only. |
| Cancel | `POST /events/{id}/cancel` `{reason}` | Any non-terminal status. A reason of 5–500 characters is required. The event and its history are kept. |

- Invalid transitions return `409`. Business-rule refusals (early open without override, window
  already over, read-only organization) return `422`.
- `MATCHING` and later statuses exist in the model, but no endpoint reaches them yet. Nothing claims
  matching has happened.

**Editing by status** (`PUT /events/{id}`; a locked field sent with a new value is a field error, not
silently ignored):

| Status | Locked |
| --- | --- |
| DRAFT | nothing |
| UPCOMING | event type |
| REGISTRATION_OPEN / CLOSED | also the opening time and the time zone |
| MATCHING and later | everything except name, description, cover and custom message |
| COMPLETED / CANCELLED | the whole event (`422`) |

- On a published event, a new opening or closing time must be in the future.
- A published event cannot lose its required dates.

## 5. Scheduler

`EventScheduler` runs every `wishmas.events.scheduler-interval` (default 60 s) when
`wishmas.events.scheduler-enabled` is true. It does two things:
- Opens `UPCOMING` events whose opening time has passed (active organizations only).
- Closes `REGISTRATION_OPEN` events whose closing time has passed.

Each step is **one SQL statement**: a guarded `UPDATE … WHERE status = … RETURNING` plus the history
`INSERT`, in a single CTE. This makes it:
- **Idempotent**: a second run finds nothing to change.
- **Restart-safe**: all state is in PostgreSQL.
- **Safe with several instances** without a distributed lock: row locks make the second instance's
  `WHERE status = …` fail, so no event moves twice and no history row is duplicated.

An event whose whole window has passed is opened and then closed in the same run. The scheduler
**never** starts matching. "Approaching date" flags are computed when the dashboard is read:
`REGISTRATION_OPENS_SOON`, `REGISTRATION_CLOSES_SOON`, `MATCHING_SOON`, `MATCHING_DATE_PASSED`,
`GIFT_DEADLINE_SOON`, `GIFT_EXCHANGE_SOON` and `REVEAL_SOON`.

## 6. API summary

| Method | Path | Who |
| --- | --- | --- |
| POST | `/api/v1/organizations/{organizationId}/events` (body may include `"publish": true`) | owner/admin |
| GET | `/api/v1/organizations/{organizationId}/events?status=&type=&search=&sort=created\|name\|giftExchange\|registrationOpens&order=asc\|desc&page=&size=` | members |
| GET | `/api/v1/events/{eventId}` (includes `permissions`) | members |
| PUT | `/api/v1/events/{eventId}` | owner/admin |
| GET | `/api/v1/events/{eventId}/dashboard` (progress, registration phase, milestones, attention; organizers also get the publish checklist and history) | members |
| POST | `/api/v1/events/{eventId}/publish` · `/registration/open` · `/registration/close` · `/cancel` | owner/admin |

- Filters are validated: unknown values return `400`.
- Search wildcards are escaped.
- `size` is at most 100.

## 7. Frontend

| Route | Page |
| --- | --- |
| `/app/organizations/:id/events` | Events tab: cards with cover, type, status, exchange date and capacity; search, status/type filters, sort, pagination; loading, empty and error states; Create action |
| `/app/organizations/:id/events/create` | Five-step wizard: Basics, Budget, Registration, Schedule + time zone, Review (Save draft / Publish) |
| `/app/events/:eventId` | Details, plus the lifecycle actions the server allows |
| `/app/events/:eventId/dashboard` | Progress, milestones, attention flags, publish checklist, history |
| `/app/events/:eventId/settings` | Settings form; locked fields are disabled |

Wizard behaviour:
- One form covers every step, so nothing is lost when moving between steps.
- "Next" validates only the current step.
- Server field errors jump to the step that holds the field.
- Date pickers get `min`/`max` limits from the earlier dates.
- Submit buttons are disabled while saving.

Confirmations:
- Settings asks before changes to dates, budget or capacity on a published event.
- Early opening is called out and recorded.
- The cancel dialog explains the consequences and needs a reason.

The design keeps the current red / white / gold Christmas palette (the brief said "deep green", but the
theme was deliberately changed to red earlier).

## 8. Tests

Backend (`src/test/java/com/wishmas/events`):
- `EventCreationTests`: owner/admin/member, organization checks, dates, DST gap, budget, participants,
  slugs, create-and-publish, input safety.
- `EventUpdateTests`: permitted fields, unauthorized users, locked and immutable fields, terminal
  states, archived organization.
- `EventLifecycleTests`: transition table, manual path, override, publish rules, cancel, members
  denied, scheduler idempotency.
- `EventAccessTests`: visibility, suspended members, tenant isolation, listing, dashboard.

Frontend: `features/events/events.test.ts` covers the form rules and field locking.

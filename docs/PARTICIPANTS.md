# Wishmas — Event Participants (Phase 07)

## 1. Model (`V6__event_participants.sql`)

- `event_participants`: one row per event and user (unique `(event_id, user_id)`); status
  `PENDING_APPROVAL | APPROVED | REJECTED | WITHDRAWN | REMOVED`; source `SELF | LINK | ORGANIZER`;
  registered/approved/rejected/withdrawn/removed timestamps, the deciding organizer and optional reason,
  `onboarding_completed_at`. CHECK constraints tie each status to its timestamp. Re-joining after
  withdrawing reuses the row, so duplicates are impossible.
- `event_participant_actions`: append-only log (JOINED, REQUESTED, ADDED, APPROVED, REJECTED, WITHDREW,
  REMOVED, ONBOARDED) with actor, reason and time.
- `events.join_link_token_hash/created_at`: the shareable join link (SHA-256 hash only, unique).

## 2. Who can register

Only **active members of the event's organization** (non-members join the organization first via an
organization invitation). Registration is possible when:

- the event is `REGISTRATION_OPEN` and its closing time has not passed, or registration is closed but
  **late registration** is allowed and matching is not yet due;
- there is a free place: approved **and pending** registrations hold places, so approvals can never
  exceed the limit;
- self sign-up is allowed, **or** the member uses a valid join link (link = the event invitation);
- they were not rejected or removed (only an organizer can add them back).

`requireOrganizerApproval` makes registrations `PENDING_APPROVAL` until an organizer approves or rejects.
Draft, upcoming, cancelled and completed events never accept registrations.

**Consistency.** Every registration change locks the event row (`SELECT … FOR UPDATE`) before checking
capacity and state, so concurrent joins are serialized; the unique constraint backs this up.

**Leaving.** Pending requests can always be cancelled; approved participants may withdraw only if the
event allows it; nobody can leave or be removed once matching starts. Organizers approve, reject or
remove (with an optional reason) and may add active members directly (approved, capacity enforced)
while the event is published and before matching. Participants cannot change their own approval.

**Onboarding.** A confirmed participant reviews budget and dates and marks themselves ready
(`onboarding_completed_at`); organizers see who has not.

## 3. API

| Method | Path | Who |
| --- | --- | --- |
| POST | `/api/v1/events/{id}/participants/join` `{linkToken?}` | members |
| POST | `/api/v1/events/{id}/participants/leave` | the participant |
| GET | `/api/v1/events/{id}/participants/me` (participation, eligibility with reason, canLeave, canCompleteOnboarding) | members |
| POST | `/api/v1/events/{id}/participants/me/onboarding` | approved participant |
| GET | `/api/v1/events/{id}/participants?status=&search=&page=&size=` | organizers: all; approved participants: approved names only |
| GET | `/api/v1/events/{id}/participants/summary` | members (status breakdown for organizers only) |
| POST | `/api/v1/events/{id}/participants` `{userId}` | organizers |
| POST | `/api/v1/events/{id}/participants/{pid}/approve` · `/reject` · `/remove` `{reason?}` | organizers |
| GET · POST · DELETE | `/api/v1/events/{id}/join-link` | organizers (POST returns the token once) |
| GET | `/api/v1/users/me/events?scope=active\|all` | the caller |

Responses expose names only (no e-mail addresses). `participantCount` on events is now the number of
approved participants.

## 4. Frontend

- Event overview and dashboard: participation panel (join with confirmation, pending, declined,
  removed, taking part with onboarding, withdrawn, leave with confirmation). Joining redirects to the
  event dashboard.
- `/app/events/:id/participants`: capacity, counts, join-link management, search, status filter,
  approve/decline/remove with reason, add member. Approved participants see a read-only name list.
- `/app/events/:id/join#t=<token>`: join-link landing page. The token is in the URL fragment (never
  sent to a server or as a referrer) and removed from the address bar once read.
- `/app/events`: My events.

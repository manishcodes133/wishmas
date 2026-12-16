# Wishmas — Secret Santa matching (Phase 09)

Package `com.wishmas.matching`. Organizers run one random draw per event; each confirmed participant then
sees only whom *they* give to. No endpoint, log line or audit row contains the full mapping.

## 1. Data (`V8__matching.sql`)

| Table | Purpose |
|---|---|
| `matching_configurations` | Per event: `prevent_reciprocal_pairs` (default on), `use_historical_exclusions` (default off). Missing row = defaults. |
| `matching_exclusions` | "giver must not draw receiver"; `mutual` blocks both directions. Unique per (event, giver, receiver). |
| `matching_runs` | One row per execution; `run_number`; `superseded_at` set when rematched. Partial unique index: one active run per event. A rematch (run > 1) requires a reason (CHECK). |
| `matching_assignments` | giver → receiver per run. Unique giver and receiver per run, no self-assignment (CHECK), partial unique indexes on active giver/receiver per event. |
| `matching_audit` | Who did what (config, exclusions, validation, execution, failure, rematch). Never pairs. |

## 2. Algorithm (`MatchingEngine`, pure, `SecureRandom`)

1. Up to 400 random single cycles (shuffle, each draws the next). A single cycle is always a derangement
   and has no reciprocal pairs when n ≥ 3. With few exclusions this succeeds immediately.
2. Otherwise exact bipartite matching (Kuhn's augmenting paths) over allowed pairs, with randomized order.
   If no perfect matching exists, the result is **IMPOSSIBLE**. If reciprocal pairs are prevented,
   up to 40 randomized matchings are tried to find one without 2-cycles (**NOT_FOUND** otherwise).
3. The result is re-validated (`isValid`) before anything is stored. There is never a partial result.

Rules: no self-assignment; exclusions (mutual = both directions); optional no-reciprocal; optional
"avoid previous pairs" = active assignments from other non-cancelled events of the same organization.

## 3. Lifecycle and concurrency

- Execute requires an organizer of an active organization, event `REGISTRATION_CLOSED`, and at least
  `max(minimumParticipants, 2)` (3 when reciprocal pairs are prevented) eligible participants
  (APPROVED and still an active member). Pending registrations are left out (shown as a note).
- The event row is locked (`SELECT … FOR UPDATE`) for the whole execution; the active-run unique index is
  a second guard. Calling execute again after success returns the existing status (idempotent).
- On success: run + assignments inserted, event moves `REGISTRATION_CLOSED → MATCHING → ACTIVE` via
  `EventLifecycle.transition` (both recorded in event history), audit `EXECUTED`.
- On failure: nothing but an `EXECUTION_FAILED` audit row is written (transaction not rolled back for
  `MatchingFailedException`, which is thrown before any other write); the event stays `REGISTRATION_CLOSED`.
- Rematch: organization **OWNER** only, event `ACTIVE`, explicit confirmation and a reason (≥ 5 chars).
  The previous run is superseded (kept for audit), all assignments replaced at once. Participants see a
  "your assignment changed" notice (`reassigned`). Notifications arrive with Phase 12.
- Rules and exclusions can change until `REVEAL_PENDING`; after a draw they affect only a rematch.

## 4. API (`/api/v1/events/{eventId}/matching`)

| Method | Path | Who | Notes |
|---|---|---|---|
| GET/PUT | `/configuration` | Organizers | Rules + exclusion list (names), `editable`. |
| POST | `/exclusions` | Organizers | `{giverUserId, receiverUserId, mutual?, reason?}`; both must be active members; 409 duplicate. |
| DELETE | `/exclusions/{id}` | Organizers | 404 if not in this event. |
| POST | `/validate` | Organizers | Readiness + per-person "no possible recipient/Santa" + a trial draw that is discarded. |
| POST | `/execute` | Organizers (rematch: owner) | `{confirm: true, rematch?, reason?}`; 409 wrong status, 422 not ready / impossible. |
| GET | `/status` | Event viewers | Members: `matched` flag only. Organizers: counts, readiness, run number, audit (50 latest). |
| GET | `/me` | Event viewers | Own recipient's name and wishlist only (`Cache-Control: no-store`). |

## 5. Privacy

- Only `MatchingStore.recipientOf/giverOf/historicalPairs` read pairs; they are package-private.
  `AssignmentService` is the single public entry point and returns pairs only to the person concerned
  (`/me`) or, via `recipientOf/giverOf`, to later modules (chat, gifts, reveal) that must not expose them.
- Organizers (including owners) cannot see assignments. Audit rows hold counts and reasons only.
- The frontend fetches `/me` only after the user clicks "Reveal", with `gcTime: 0`.

## 6. Frontend

- `features/matching/MatchingPage` (tab **Matching**, organizers): status, stats, readiness check,
  run confirmation, rules, `ExclusionsCard`, owner-only rematch with reason, history.
- `features/matching/MySantaPage` (tab **My Secret Santa**, approved participants once the event is
  active or later): reveal-on-click, recipient name and wishlist via `RecipientWishlistView`.

## 7. Limitations

- The exclusion picker lists the first 100 confirmed participants (API page limit).
- Joining, approving, leaving and removal are blocked from `MATCHING` on (Phase 07 rules), so the
  participant set is fixed by the draw. A participant without an assignment sees "No assignment for you".
- If a matched member later leaves the organization, their pairs remain; organizers can rematch.
- Above 3000 participants only the random-cycle strategy runs.

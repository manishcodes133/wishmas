# Guess Your Santa and the final reveal (Phase 15)

The reveal ends a Secret Santa event. Before it, participants can guess who their Santa is. At the
reveal, each participant learns their own Santa, and only that. The event then becomes COMPLETED.

Backend package: `com.wishmas.reveal`. Frontend: `features/reveal/`, route `/app/events/{id}/reveal`.

## 1. Data (`V14__reveal.sql`)

| Table | Purpose |
|---|---|
| `reveal_settings` | Organizer settings per event. A missing row means the defaults below. |
| `event_reveals` | One row per revealed event: run, trigger (`SCHEDULED` or `MANUAL`), who revealed it, when, participant count, `archived_at`. Its primary key makes the reveal idempotent. |
| `santa_guesses` | One row per guess: guesser, guessed person, attempt number and matching run. Uniqueness: one row per attempt and one per person guessed. A CHECK forbids self-guesses. |

The reveal date stays in `events.reveal_scheduled_at`, interpreted in the event's time zone. The
event form locks it once matching starts. After that, organizers change it in the reveal settings
(`Event.rescheduleReveal`). The same rules apply as in the form: it must be in the future, after
matching, and on or after the gift exchange.

`matching_assignments` is never copied or changed. Whether a guess was right is not stored. It is
computed when read, and only after the reveal.

### Settings and defaults

| Setting | Default | Notes |
|---|---|---|
| `guessing_enabled` | on | |
| `max_guesses` | 1 | Between 1 and 5. A guess can't be changed or withdrawn. |
| `guess_deadline` | none | Guessing closes at this deadline or at the reveal, whichever is first. The deadline must be before the reveal. |
| `auto_reveal` | on | On: the scheduler reveals at the reveal date, which must be set. Off: only an organizer's "Reveal now" reveals. |
| `reveal_message` | none | Up to 1,000 characters of plain text, shown with every reveal. |
| `post_reveal_chat` | `READ_ONLY` | `READ_ONLY`: the chat can be read but not written. `ANONYMOUS`: chat continues and the Santa keeps their persona. `IDENTIFIED`: chat continues and the recipient sees the Santa's real name. |
| `gift_updates_after_reveal` | on | Santas can still update gifts and recipients can still confirm them after the reveal. |
| `archive_after_days` | never | Between 1 and 365. After this many days, chat and gift tracking become read-only. Nothing is deleted. |

After the reveal, only the message and the post-reveal settings can change. The guessing settings and
the reveal mode are kept as they were.

## 2. Flow and lifecycle

```
ACTIVE ──(guess deadline or reveal time passes)──▶ REVEAL_PENDING ──(reveal)──▶ COMPLETED
ACTIVE ─────────────────────────(reveal: both moves in one transaction)───────▶ COMPLETED
```

**Phases** (the `phase` field of the API):
- `NOT_READY`: there has been no draw yet, or the event was cancelled.
- `GUESSING`: the event is ACTIVE and guessing is open.
- `WAITING`: guessing has closed and the reveal is pending.
- `REVEALED`: the reveal has happened.

**`RevealScheduler`** runs every 60 s by default (`wishmas.reveal.*`). It does three things:
1. Reveals events whose automatic reveal is due.
2. Moves ACTIVE events whose guessing has closed to REVEAL_PENDING.
3. Archives events whose post-reveal period has passed.

Each event is handled in its own transaction, under its row lock. The scheduler re-checks the event
before acting.

**The reveal engine** (`RevealService.perform`) works like this:
1. It locks the event row.
2. If `event_reveals` already has a row for the event, or the event is COMPLETED, it does nothing.
3. Otherwise it checks that:
   - the event is ACTIVE or REVEAL_PENDING;
   - there is an active matching run;
   - the run has at least 2 assignments;
   - the organization is active.
4. It moves the event through the lifecycle (`EventLifecycle.transition`), with history rows.
5. It inserts the `event_reveals` row.
6. It sends `FINAL_REVEAL` to every approved participant.

All of this is one transaction, so a failure rolls everything back and there is no partial reveal.
A manual "Reveal now" repeated after the reveal returns the revealed state. Scheduler runs on several
instances are serialized by the row lock and the primary key. `EventLifecycle` no longer sends
`EVENT_COMPLETED`, because COMPLETED is reached only through the reveal, which already notifies.

## 3. API (`/api/v1/events/{eventId}/reveal`)

| Method | Path | Who | Notes |
|---|---|---|---|
| GET | `` | Members who can view the event | Returns the caller's view: phase, reveal time and zone, guessing state, own guesses, candidates while guessing is open. After the reveal it adds: own Santa, the message, post-reveal behaviour and aggregate figures. Organizers also get the settings, whether they can reveal now, and statistics. |
| POST | `/guesses` | Approved participants who have a Santa | Body: `{ guessedUserId }`. The answer is the same whether the guess is right or wrong (rules below). |
| PUT | `/settings` | Organizers | Takes the fields from §1. `revealAt` and `guessDeadline` are local date-times in the event's time zone. |
| POST | `` | Organizers | Reveals now. Idempotent. |

**Guess rules:**
- Guessing must be open: it is enabled, the event is ACTIVE, the deadline has not passed and the
  organization is active.
- The caller can't guess themselves (400).
- The person guessed must be in the draw (400).
- The caller must have guesses left (422).
- The same person can't be guessed twice (409).
- Rate limit: 20 guesses per 10 minutes per user.

## 4. Privacy

**Before the reveal:**
- No response names anyone's Santa.
- Candidates are every matched participant except the caller. The list is never filtered by the
  caller's assignment, so it reveals nothing.
- Guess responses and errors never depend on whether the guess is right.
- `correct` is absent from guesses.
- Organizers see counts only: participants, people who guessed, gifts delivered.

**After the reveal:**
- `revealed.giver` is the caller's own Santa only. It comes from `assignmentOfReceiver` for the caller.
- `correct` is computed only for the caller's own guesses.
- The aggregate "correct guessers" figure is a count, never names.
- No endpoint lists pairs. Organizers do not get a pair list either.

**Chat after the reveal:**
- In `IDENTIFIED` mode only the recipient's own conversation shows the Santa's name, and they have
  just been told it.
- Notification labels follow the same rule.

## 5. Frontend

The "Guess & reveal" tab (later "Reveal") is shown to approved participants once the event is
matched, and to organizers.

**Before the reveal:**
- A festive countdown card. Its digits are hidden from screen readers; a once-a-minute summary is
  announced instead.
- If the reveal is manual, a "the organizers will reveal soon" waiting text.
- The guess panel: a searchable radio list and a confirmation dialog. After the reveal it shows the
  results.

**After the reveal:**
- A short gift-opening animation, played once per device. It can be skipped, and it is near-instant
  with reduced motion.
- The revealed Santa's profile: avatar, name, username and bio, plus links to the gift and the chat.
- The organizer's message.
- The completion summary: participants, gifts delivered, correct guessers, and what stays open.

**Organizers:**
- A "Reveal now" card with a confirmation dialog and the reason when it is unavailable.
- The settings form.

The view is re-read every 2 minutes, and every 15 s within 2 minutes of the reveal. When the server
has revealed, the event, chat and gift data are refreshed.

## 6. Limitations

- There is no reveal reminder before the reveal. The general reminder engine is unchanged.
- An archived event stays COMPLETED and is still listed. Archiving makes chat and gift tracking
  read-only. Games are already read-only once the event is COMPLETED. The Christmas Wall is not
  affected by archiving.
- Organizers who are not participants receive no `FINAL_REVEAL` notification.

# Wishmas — Christmas games and greeting cards (Phase 14)

The games live in the `com.wishmas.games` package and the cards in `com.wishmas.cards`. Every activity is optional and set up per event.
Each one stays **off until an organizer switches it on**, and none of them touch matching, gifts, chat or the
wall.

## 1. Data (`V13__games_and_cards.sql`)

| Table | Purpose |
|---|---|
| `event_activities` | One row per event and activity (`TRIVIA`, `EMOJI`, `DAILY_CHALLENGE`, `SPIN_WHEEL`, `GREETING_CARDS`). It holds `enabled`, `leaderboard_enabled`, `allow_anonymous` (cards), `max_attempts` (1–20) and `question_count` (3–30), plus `question_sets` (trivia). A missing row means the activity is off. |
| `trivia_questions` | Trivia questions written by the organizers: 2–4 options and the index of the correct one. |
| `trivia_sessions` / `trivia_answers` | Each attempt has a fixed question order, a status, a score and a count of correct answers. Only one attempt per person can be running at a time (partial unique index). Each attempt has a unique attempt number. Answers are stored with one row per position. |
| `emoji_progress` | Per person and puzzle: number of guesses, when it was solved, whether they gave up, and points. |
| `daily_challenge_completions` | One completion per person and day in the event's time zone, with an optional private note. |
| `spin_results` | One spin per person and day in the event's time zone: the outcome and when it was completed. |
| `greeting_cards` | Sender, recipient, template, message, an `anonymous` flag, a status (`SCHEDULED`, `DELIVERED` or `CANCELLED`), `deliver_at`, `delivered_at`, `read_at` and `recipient_removed`. |

The migration also adds the notification category `ACTIVITIES` to both category CHECK constraints.

Built-in content lives in `GameCatalog` and is referenced by stable keys:
- 3 trivia sets of 12 questions each
- 18 emoji puzzles
- 24 daily challenges
- 12 spin outcomes
- 8 card templates

## 2. Access and rules

- **Who can use activities:**
  - Organizers (OWNER/ADMIN) and approved participants can see the event's activities. Anyone else gets
    403, or 404 if they can't see the event at all.
  - Only approved participants can play or send cards. Organizers who are not participants can set things
    up and see leaderboards and how many people completed the day's challenge.
- **When:** play and sending stop while the event is a draft or after it is completed or cancelled, and
  while the organization is not active. Results stay readable.
- **Scoring:** every score is computed by the server; the client never sends one.
  - **Trivia:** the server picks the questions at random (`SecureRandom`) from the chosen sets when an
    attempt starts. Questions are sent one at a time without the answer, and each answer is checked on the
    server.
    - 10 points per correct answer.
    - Each person gets a configurable number of attempts, and the best completed attempt counts.
    - Answering a position that is not the current one returns 409.
    - A custom question deleted during an attempt becomes a "continue" step worth 0 points.
  - **Emoji guessing:** 3 guesses per puzzle.
    - A correct guess scores 3, 2 or 1 points depending on whether it was the first, second or third.
      Giving up scores nothing.
    - Answers are compared after normalising them (accents, punctuation and leading articles removed),
      allowing a small edit distance: 1 for answers of 5 characters or more, 2 for 12 or more.
    - The answer is revealed only after a correct guess, after 3 wrong guesses, or after giving up.
  - **Daily challenge:**
    - The challenge rotates each day in the event's time zone, with an offset per event.
    - Each person can complete it once a day. Their note is private to them.
    - The page shows the person's streak and the last 7 days.
    - The leaderboard counts days completed.
- **Spin wheel:** one free spin per day, drawn by the server. Every outcome is a festive task, such as
  "share a joke" or "send a card". There are no points, no prizes and no paid spins, and the wheel has no
  leaderboard.
- **Leaderboards:** trivia, emoji and daily challenge each have one, and organizers can switch each off. A
  leaderboard shows the top 20 approved participants plus the caller's own rank. Ties go to whoever got
  there first.
- **Cards:**
  - A card goes to another approved participant of the event. It needs a valid template and a plain-text
    message of 1–1000 characters.
  - It is anonymous only if the organizers allow that, and the recipient never receives the sender of an
    anonymous card.
  - It is sent now, or scheduled between 5 minutes and 60 days ahead.
  - Senders can cancel a scheduled card. Recipients can mark a card read or remove it.
  - On delivery, the recipient gets a `GREETING_CARD` notification (in-app and e-mail). It says "Someone"
    for anonymous cards.
- **Rate limits per user:**
  - 60 trivia answers per minute
  - 30 emoji guesses per minute
  - 20 cards per day (`CARDS_PER_DAY`)
- **Card delivery job:** `CardDeliveryJob` runs every 60 s by default and claims due cards with
  `FOR UPDATE SKIP LOCKED`, so several instances can run it. A card is cancelled instead of delivered if:
  - the event was cancelled, or cards were switched off
  - the sender or the recipient is no longer an approved participant

## 3. API (`/api/v1/events/{eventId}`)

| Method | Path | Notes |
|---|---|---|
| GET | `/activities` | Settings and the caller's progress. Participants see only activities that are on. Also returns the trivia sets with their question counts. |
| PUT | `/activities/{activity}` | Organizers: `{ enabled, leaderboardEnabled?, allowAnonymous?, maxAttempts?, questionCount?, questionSets? }`. |
| GET / POST / DELETE | `/activities/trivia/questions[/{id}]` | Organizers: the event's own questions, with answers. |
| GET | `/games/{TRIVIA\|EMOJI\|DAILY_CHALLENGE}/leaderboard` | |
| GET / POST | `/games/trivia/session` | The running attempt (204 if there is none) / start or resume an attempt. |
| POST | `/games/trivia/session/{id}/answers` | `{ position, choice }` → whether it was correct, the correct index, the points and the updated session. |
| GET | `/games/emoji` | The board. Answers are included only for finished puzzles. |
| POST | `/games/emoji/{key}/guesses`, `/give-up` | |
| GET / POST | `/games/daily` | Today's challenge / complete it with `{ response? }`. |
| GET / POST | `/games/spin`, POST `/games/spin/complete` | |
| GET | `/cards/settings`, `/cards/recipients`, `/cards/received`, `/cards/sent` | |
| POST | `/cards` | `{ recipientUserId, template, message, anonymous?, deliverAt? }`. |
| POST / DELETE | `/cards/{id}/read`, `/cards/{id}` | Mark read / remove (recipient) or cancel (sender of a scheduled card). |

## 4. Frontend

`features/games`:
- `GamesPage` is the dashboard. It shows activity tiles with the caller's progress and the leaderboards, and
  for organizers an `ActivitySettingsPanel` with the switches, trivia settings and a
  `CustomQuestionsDialog`.
- One screen per game: `TriviaPage`, `EmojiPage`, `DailyChallengePage`, and `SpinWheelPage` (an SVG wheel
  that lands on the server's outcome and respects reduced motion).
- Shared pieces: `LeaderboardCard` and `GameShell`.

`features/cards`:
- `CardsPage` is the gallery, with Received and Sent views.
- `CardComposerDialog` has a design picker, recipient, message, an anonymous option, scheduling and a
  preview.
- `CardArt` renders the 8 designs defined in `designs.ts`.

`EventFrame` shows a "Games" tab for organizers, or when any game is on, and a "Cards (n)" tab when cards
are on.

## 5. Configuration

| Property | Env | Default |
|---|---|---|
| `wishmas.cards.per-day` | `CARDS_PER_DAY` | 20 |
| `wishmas.cards.delivery-enabled` | `CARDS_DELIVERY_ENABLED` | `true` (`false` in tests) |
| `wishmas.cards.delivery-interval` | `CARDS_DELIVERY_INTERVAL` | `60s` |

## 6. Limitations

- **Content:** the built-in content is English only. Organizers can add trivia questions but not emoji
  puzzles, challenges or spin outcomes.
- **Daily notes:** they aren't shared with other participants.
- **Card delivery:** a scheduled card is delivered at the job's next run after its time, so up to about a
  minute late.

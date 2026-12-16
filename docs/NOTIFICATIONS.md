# Wishmas: Notifications, e-mail and reminders (Phase 12)

The code lives in package `com.wishmas.notifications`. Other modules call the public `Notifier` component inside their own
transaction. A notification is stored in the same transaction as the change that caused it, so a
rolled-back change never notifies anyone.

## 1. Data (`V11__notifications.sql`)

| Table | Purpose |
|---|---|
| `notifications` | One row per user and notification: type, category, title, body, optional app-relative `link` (CHECK: starts with `/`, not `//`), `event_id`, `in_app`, `read_at`. `dedupe_key` is unique per user, so a retried trigger never duplicates. `collapse_key` has a partial unique index while unread: repeated events (chat messages, approval requests) refresh one unread row instead of piling up. |
| `notification_deliveries` | The e-mail outbox (and an `IN_APP` record). Status `PENDING/SENDING/SENT/FAILED/SKIPPED/CANCELLED`, attempts, `next_attempt_at`, `locked_until`, `last_error`, `sent_at`. Unique `(notification_id, channel)`. |
| `notification_preferences` | Global e-mail and in-app switches, and the reminder frequency `NORMAL/MINIMAL/OFF`. Defaults apply when there is no row. |
| `notification_category_preferences` | Per-category e-mail/in-app overrides. |
| `reminder_schedules` | Planned reminders per event: `type`, `due_at`, `target_at` (the deadline), `final_occurrence`, status `SCHEDULED/PROCESSING/DONE/CANCELLED/FAILED`, lease, attempts, recipient count. Unique `(event_id, type, due_at)`. |

## 2. Triggers

| Source | Notifications |
|---|---|
| Participants | Registration confirmed or received, approved, rejected or removed. A pending request also notifies organizers, collapsed into one unread "approval needed" row per event. |
| Matching | `MATCHING_COMPLETED` to every matched participant, or `ASSIGNMENT_CHANGED` after a rematch. It carries no names. |
| Chat | `CHAT_MESSAGE`, collapsed per conversation. A message from the Santa is labelled with the persona, never the real name. |
| Event lifecycle | `EVENT_CANCELLED` (with the reason) to participants. Since Phase 15, COMPLETED is reached only through the reveal, so `EVENT_COMPLETED` is no longer sent. |
| Invitations | In-app note to an existing user invited to an organization (the invitations module already sends its own e-mail). |
| Reminder engine | See §4. |
| Christmas Wall (Phase 13) | `ANNOUNCEMENT` goes to participants and organizers, except the author. `WALL_COMMENT` goes to the post's author, in-app only, merged per post. `WALL_REPORT` goes to organizers, in-app only, merged per event. |
| Greeting cards (Phase 14) | `GREETING_CARD` (category `ACTIVITIES`) goes to the recipient on delivery. It says "Someone" for anonymous cards. |
| Reveal (Phase 15) | `FINAL_REVEAL` goes to every approved participant when the event is revealed. It links to the reveal page and carries no names. |

Categories are ACCOUNT, INVITATIONS, REGISTRATION, REMINDERS, MATCHING, CHAT, GIFTS, ANNOUNCEMENTS and EVENT_UPDATES.
ACCOUNT is mandatory: it ignores preferences and cannot be changed in the API.

How preferences apply: a channel is used only when its global switch is on and the category allows it. Reminders
also follow the frequency setting:
- `OFF`: no reminders.
- `MINIMAL`: only the final reminder before each deadline.

## 3. E-mail delivery (`EmailDeliveryWorker`)

The worker is scheduled every 15 s by default:
1. It claims up to 20 due `PENDING` rows with `FOR UPDATE SKIP LOCKED` and a 5-minute lease, so several backend
   instances can run it safely.
2. Before sending, it checks again that the user is active, the e-mail address is verified, and the preferences
   still allow e-mail. If any check fails, the row becomes `SKIPPED`.
3. The e-mail is branded HTML with a plain-text part (`NotificationEmailTemplate`, everything escaped). Links are
   `FRONTEND_BASE_URL` plus the stored path, and the footer links to `/app/notifications/settings`.
4. On failure it retries after 1 m, 5 m, 30 m and 2 h. After `max-attempts` (default 5) the row becomes `FAILED`
   with the last error.

Delivery is at least once: if a crash happens between SMTP accepting the mail and the commit, the mail can be
sent twice.

## 4. Reminders (`ReminderEngine`)

The engine runs every 60 s by default. For each running event it plans the reminders below. Each one is due
at a local time of day computed in the event's time zone.

| Type | When | Recipients |
|---|---|---|
| `EVENT_INVITATION` | When registration opens | Active organization members who have no participant row |
| `REGISTRATION_CLOSING` | 1 day before registration closes | Same as above |
| `WISHLIST_INCOMPLETE` | 3 days and 1 day before matching (or registration close) | Approved participants whose wishlist is not complete |
| `GIFT_DEADLINE` | 3 days and 1 day before the purchase deadline | Active Santas whose gift is still `NOT_STARTED/PLANNING/SELECTED` |
| `GIFT_EXCHANGE` | 1 day before the exchange | All active Santas |

Planning is idempotent:
- It inserts the rows that are missing.
- It cancels rows that no longer apply, for example after the event status or a date changes.
- When several occurrences are already in the past, only the latest one is kept, so a backend that was down
  does not send a burst of stale reminders.

Processing:
- Due rows are claimed with `SKIP LOCKED` and a 10-minute lease, then handled in their own transaction.
- Each recipient's notification uses the dedupe key `reminder:{scheduleId}`, so a retry never sends twice.
- Failures back off and end as `FAILED`.

## 5. API (`/api/v1/notifications`, authenticated, own data only)

| Method | Path | Notes |
|---|---|---|
| GET | `/?unreadOnly&page&size` | The caller's in-app notifications, newest first. Returns a `PageResponse`. |
| GET | `/unread-count` | `{ count }` |
| POST | `/{id}/read` | Marks the caller's own notification as read. Another user's id gives 404. |
| POST | `/read-all` | Marks all of the caller's notifications as read. |
| GET / PUT | `/preferences` | Global switches, reminder frequency and categories. Mandatory categories in the PUT body are ignored. |

Real-time updates use STOMP. After commit, the server pushes `{ type: "NOTIFICATION", notification }` to the owner's own
`/user/queue/notifications`, which is now one of the allowed subscriptions. The client reloads the count and the
list when it receives the push.

## 6. Frontend (`features/notifications`)

- **Bell in `AppShell`:** shows an unread badge and a dropdown with the latest 6 notifications, "Mark all as read",
  and links to the center and the settings. The count updates live over the shared STOMP connection and is
  also polled every 2 minutes as a fallback.
- **`/app/notifications`:** the notification center, with an all/unread filter, pagination and "mark all as read".
  Opening an item marks it read.
- **`/app/notifications/settings`:** channel switches, reminder frequency, and a per-category table. Mandatory
  categories are locked.

## 7. Configuration

| Property | Env | Default |
|---|---|---|
| `wishmas.notifications.jobs-enabled` | `NOTIFICATION_JOBS_ENABLED` | `true` (`false` in tests) |
| `wishmas.notifications.email-interval` | `NOTIFICATION_EMAIL_INTERVAL` | `15s` |
| `wishmas.notifications.reminder-interval` | `NOTIFICATION_REMINDER_INTERVAL` | `60s` |
| `wishmas.notifications.email-batch-size` | `NOTIFICATION_EMAIL_BATCH_SIZE` | `20` |
| `wishmas.notifications.max-attempts` | `NOTIFICATION_MAX_ATTEMPTS` | `5` |

## 8. Privacy

- Notifications never name a Santa:
  - Matching notifications carry no names.
  - Chat notifications from the Santa use the persona.
  - Gift and reminder texts never mention who gives to whom.
- Every query is scoped to the caller's user id.
- Links are app-relative paths. Open redirects are blocked by a DB CHECK.

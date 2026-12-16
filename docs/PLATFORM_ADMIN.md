# Platform administration, moderation, analytics and audit (Phase 16)

Platform administration is separate from organization administration. Organization roles (OWNER,
ADMIN, MEMBER) live on `memberships`. Platform roles live on `users.platform_role`. One never grants
the other.

| Platform role | Can do |
|---|---|
| `USER` | Nothing at platform level. |
| `PLATFORM_MODERATOR` | Overview, platform analytics, the moderation queue and its notes and statuses, hiding reported wall content, reading reported content with a justification. |
| `PLATFORM_ADMIN` | Everything above, plus: users (suspend, reinstate, platform role), organizations (suspend, lift), events (cancel), the audit log, revealing the author of chat or anonymous content (with a justification), suspending a reported author. |

`PlatformAccess` reads the role from the database on every request; it does not trust the token.
Changing someone's role signs them out everywhere, so their next token carries the new role.

**Granting the first admin** (no API can do it, by design):

```sql
UPDATE users SET platform_role = 'PLATFORM_ADMIN' WHERE email = '<their e-mail>';
```

The person then signs out and back in.

## 1. Data (`V15__platform_admin.sql`)

- **`users`:**
  - `platform_role` is now `USER`, `PLATFORM_MODERATOR` or `PLATFORM_ADMIN`. Existing `ADMIN` rows
    were migrated to `PLATFORM_ADMIN`.
  - `status` gains `SUSPENDED`.
  - New columns: `suspended_at`, `suspended_by`, `suspension_reason`.
- **`organizations`:** new `suspended_at` and `suspension_reason` (the `SUSPENDED` status already
  existed).
- **`audit_log`:** append-only; a trigger rejects UPDATE and DELETE.
  - Columns: `scope` (`PLATFORM`, `ORGANIZATION`, `SYSTEM`), `action`, actor, target, organization,
    event, and `details` (a JSON object of at most 4 KB).
- **`user_reports`:** reports about a person.
  - Both people must belong to the same organization.
  - A user can't report themselves.
- **`moderation_reviews`:** the platform review state of any report, keyed by `(source, report_id)`.
  - Sources: `CHAT_MESSAGE`, `WALL_POST`, `WALL_COMMENT`, `USER`.
  - A missing row means `OPEN`.
  - The organizers' own handling of wall reports (`wall_reports.status`) is unchanged and separate.
- **`moderation_notes`:** moderator notes on a report.

## 2. Suspension

- **Users:** only a platform admin can suspend a user, never themselves and never another platform
  admin (remove that role first). A suspension:
  - revokes every refresh token;
  - makes `ActiveAccountInterceptor` reject every REST request from that account with 403
    `ACCOUNT_SUSPENDED`, which the frontend treats as a sign-out;
  - makes the STOMP interceptor refuse CONNECT and SEND.

  When a suspended user signs in with the correct password, they are told the account is suspended.
  A wrong password still gets the generic message.
- **Organizations:** a suspended organization is read-only for everyone. Its owner can't lift the
  suspension; only a platform admin can.
- **Events:** a platform admin can cancel any non-final event (`EventLifecycle.cancelByPlatform`).
  Participants are notified with the reason.

## 3. Moderation

The queue combines reports from chat messages, wall posts, wall comments and users, together with
their review status. Views: needs attention (`OPEN` and `IN_REVIEW`), closed, and all.

**Privacy by default:**
- The queue and case view show metadata only: reason, the reporter's details, organization, event,
  status and notes.
- The author is shown only for user reports and for named wall content.
- **Reported text** is returned by `POST …/content` after a justification of at least 20 characters.
  It is rate-limited and audited as `MODERATION_CONTENT_VIEWED`. For chat, only the reported message
  is returned, never the conversation.
- **Author identity** of a chat message or anonymous wall content is returned by `POST …/author`.
  Only admins can use it, with a justification, and it is audited as
  `MODERATION_IDENTITY_REVEALED`. For chat, the author may reveal a Secret Santa pairing, so the
  dialog warns about this.
- **Assignment mappings** are never exposed by moderation, analytics or administration.

**Resolution actions:**
- *Start review* (assigns the case to you), *Resolve: no action*, *Resolve: user warned*,
  *Dismiss*, *Reopen*.
- *Hide content*: wall items only. It sets `status = 'HIDDEN'` and resolves the case as
  `CONTENT_HIDDEN`.
- *Suspend author*: admins only. It suspends the reported user or author without showing who they
  are, and resolves the case as `USER_SUSPENDED`.

Every action writes an audit row whose target is the report. The case history is read from those
rows.

**User reports:** `POST /api/v1/users/{userId}/reports` with `{organizationId, reason, details?}`.
- Both people must be members of that organization; otherwise the answer is 404.
- Rate limit: 10 per day.
- One open report per reporter and person.
- In the members list, the row menu now has "Report to Wishmas" for every other member.

## 4. Analytics (counts only)

**Organization:** `GET /api/v1/organizations/{id}/analytics`, for the owner and admins.
- Events by status, distinct participants and registrations.
- Registration completion: approved ÷ (approved + pending).
- Wishlist completion: completed wishlists ÷ approved participants.
- Matching completion: drawn events ÷ events past registration.
- Gift progress by stage, across current draws.
- Event completion: completed ÷ published events.
- A breakdown for the latest 50 events.

**Platform:** `GET /api/v1/admin/analytics?days=7..90`, for staff.
- Totals: organizations, users, events and active events.
- Events by status.
- Daily counts by UTC day: new users, registrations, new events, new organizations, chat messages,
  wall posts and greeting cards.

No query reads wishlist text or message bodies. Assignments are joined only to count gifts.

## 5. Audit log

`AuditLog` writes inside the action's own transaction (it refuses to write without one), so an
action and its audit row commit together or not at all. Details are allow-listed by type and text is
clipped to 200 characters. Never recorded: passwords, tokens, e-mail addresses, message contents,
wishlist contents, assignment pairs.

| Area | Actions |
|---|---|
| Organizations | `ORGANIZATION_CREATED`, `ORGANIZATION_ARCHIVED`, `ORGANIZATION_RESTORED`, `MEMBER_ROLE_CHANGED`, `MEMBER_STATUS_CHANGED`, `MEMBER_REMOVED` |
| Invitations | `INVITATIONS_CREATED` (per invitation id, no address), `INVITATION_RESENT`, `INVITATION_REVOKED` |
| Events | `EVENT_CREATED`, `EVENT_CANCELLED`, `MATCHING_EXECUTED`, `REMATCH_EXECUTED` (run number, count, reason), `EVENT_REVEALED`, `EVENT_REVEALED_SCHEDULED` |
| Platform | `USER_SUSPENDED`, `USER_REINSTATED`, `PLATFORM_ROLE_CHANGED`, `ORGANIZATION_SUSPENDED`, `ORGANIZATION_UNSUSPENDED`, `EVENT_CANCELLED_BY_PLATFORM` |
| Moderation | `USER_REPORTED`, `MODERATION_STATUS_CHANGED`, `MODERATION_NOTE_ADDED`, `MODERATION_CONTENT_VIEWED`, `MODERATION_IDENTITY_REVEALED`, `MODERATION_CONTENT_HIDDEN` |

The viewer is `GET /api/v1/admin/audit`, for admins only. Filters: action, scope, actor,
organization, target, from, to. Results are paged, newest first. The existing histories
(`event_status_changes`, `matching_audit`) are unchanged.

## 6. API summary (`/api/v1/admin`)

| Method | Path | Role |
|---|---|---|
| GET | `/overview` | staff |
| GET | `/users?q&role&status&page&size` | admin |
| POST | `/users/{id}/suspend`, `/users/{id}/reinstate` `{reason}` | admin |
| PUT | `/users/{id}/role` `{role}` | admin |
| GET | `/organizations?q&status&page&size` | admin |
| POST | `/organizations/{id}/suspend`, `/organizations/{id}/unsuspend` `{reason}` | admin |
| GET | `/events?q&status&page&size` | admin |
| POST | `/events/{id}/cancel` `{reason}` | admin |
| GET | `/moderation?view&source&page&size` | staff |
| GET | `/moderation/{source}/{id}` | staff |
| PUT | `/moderation/{source}/{id}/status` `{status, resolution?, note?}` | staff |
| POST | `/moderation/{source}/{id}/notes` `{body}` | staff |
| POST | `/moderation/{source}/{id}/content` `{justification}` | staff |
| POST | `/moderation/{source}/{id}/author` `{justification}` | admin |
| POST | `/moderation/{source}/{id}/hide` `{body?}` | staff |
| POST | `/moderation/{source}/{id}/suspend` `{reason}` | admin |
| GET | `/analytics?days` | staff |
| GET | `/audit?…`, `/audit/actions` | admin |

## 7. Frontend

The `/admin` area is open to staff. The navigation hides admin-only pages from moderators, and a
nested route guard also blocks them; the backend enforces the same rules.

Pages:
- Overview, with live counts.
- Analytics: a period selector and one bar chart per metric, each with a hover tooltip and a table
  view.
- Organizations, Users and Events: search, filters, paging, and actions that need a written reason.
- Moderation: a queue and a case dialog with notes, history, gated content and author reveal, and
  the actions from §3.
- Audit log.

Organization pages gain an **Analytics** tab, visible to owners and admins.

## 8. Limitations

- There are no staff notifications for new reports; the queue has to be checked.
- Chat messages can't be hidden (the chat schema has no hidden state). Use suspension instead.
- A "warned" resolution is recorded only; no warning message is sent to the user.
- Platform analytics use UTC days, and the per-day subqueries are fine at the current scale.
- A suspended user's open WebSocket can still receive pushes until its token expires (15 min or
  less); sending is blocked at once.

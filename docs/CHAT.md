# Wishmas — Anonymous Secret Santa chat (Phase 10)

Package `com.wishmas.chat` (+ `security/StompAuthChannelInterceptor`). Each assignment of the event's
current matching gets one conversation between the Santa and their recipient. The recipient sees the
Santa only as a persona; the Santa sees the recipient's name (which the assignment already told them).

## 1. Data (`V9__chat.sql`)

| Table | Purpose |
|---|---|
| `chat_conversations` | One per (matching run, Santa); unique recipient per run too. Holds the Santa's persona, `last_seq`, pause state (`blocked_by_user_id`). |
| `chat_conversation_members` | The two members, their role (`SANTA`/`RECIPIENT`) and read marker `last_read_seq`. |
| `chat_messages` | Per-conversation `seq`; `(conversation, sender, client_message_id)` unique for duplicate protection; body 1–1000 characters. |
| `chat_message_reports` | Reports (reason, optional details), one per message and reporter, status `OPEN` for moderation (Phase 16). |

Conversations are created on first access (`GET /events/{id}/chats`). After a rematch the old
conversations belong to a superseded run and are no longer reachable.

## 2. Anonymity

- Personas ("Frosty Reindeer", "Midnight Owl", …) are drawn with `SecureRandom` per conversation, so the
  same person has unrelated personas in different events.
- Responses never contain user ids, e-mails, avatars or the Santa's name; messages carry only the
  sender's role and a `mine` flag. `clientMessageId` is returned only to its sender.
- Inherent limit: in a 2-person event (or with reciprocal pairs allowed) a participant can deduce who
  their Santa is. The matching rule "No swaps" (default on) prevents this.

## 3. REST API

| Method | Path | Notes |
|---|---|---|
| GET | `/api/v1/events/{eventId}/chats` | The caller's conversations (as Santa, as recipient) with unread counts, read markers, preview, `canSend`/`readOnlyReason`. |
| GET | `/api/v1/chats/unread` | `{ total }` across current conversations. |
| GET | `/api/v1/chats/{id}` | One conversation. |
| GET | `/api/v1/chats/{id}/messages?before=&size=` | History, newest page first (≤ 50); messages ascending within a page; `hasMore`. |
| POST | `/api/v1/chats/{id}/messages` | `{ clientMessageId, body }`. Idempotent per `clientMessageId`. |
| PUT | `/api/v1/chats/{id}/read` | `{ upToSeq }` (forward only, clamped). Notifies the other member (read receipt). |
| POST / DELETE | `/api/v1/chats/{id}/block` | Pause / resume. Either member may pause; only they can resume (409 otherwise). |
| POST | `/api/v1/chats/{id}/messages/{messageId}/report` | `{ reason: HARASSMENT|INAPPROPRIATE|SPAM|IDENTITY|OTHER, details? }`. Only the other member's messages; 409 if already reported. |

Every call checks: caller is a member, the conversation belongs to the event's active matching run, the
event is ACTIVE, REVEAL_PENDING or COMPLETED, the caller can see the event (active membership) and is an
APPROVED participant. Otherwise **404**.

Sending additionally requires all of these, otherwise **422**:
- The event is ACTIVE or REVEAL_PENDING. A COMPLETED event also qualifies when the organizer allows
  chat after the reveal (`ANONYMOUS` or `IDENTIFIED`) and the event is not archived; see
  [REVEAL.md](REVEAL.md).
- The organization is active.
- The conversation is not paused.

In `IDENTIFIED` mode after the reveal, the recipient's conversation title shows the Santa's real name.

Responses are `Cache-Control: no-store`.

## 4. WebSocket (STOMP 1.2)

- Endpoint `/ws` (raw WebSocket, subprotocol `v12.stomp`). The handshake is public at HTTP level and
  limited to `CORS_ALLOWED_ORIGINS`; no credential is ever put in the URL.
- **CONNECT** must send the header `Authorization: Bearer <access token>`; it is verified like REST.
  Later frames are refused once that token has expired; the client reconnects with a fresh token.
- **SUBSCRIBE** is allowed only to `/user/queue/chat` and `/user/queue/errors` (the caller's own queues).
  Conversations are never subscribed to directly: the server routes each event to the two members.
- **SEND** only to `/app/**`:
  - `/app/chat.send` `{ conversationId, clientMessageId, body }`
  - `/app/chat.read` `{ conversationId, upToSeq }`
  Membership is re-checked per frame. Failures go to `/user/queue/errors` as `{ code, message, clientMessageId }`.
- Events on `/user/queue/chat`:
  - `{ type: "MESSAGE", conversationId, eventId, message }`
  - `{ type: "READ", conversationId, eventId, readUpToSeq }`
  - `{ type: "STATUS", conversationId, eventId, blocked }`
- Messages are pushed only **after** the storing transaction commits. Heart-beats 10 s both ways;
  frame size limit 16 KiB.

## 5. Safety

- Rate limits (Redis): `CHAT_MESSAGES_PER_MINUTE` (default 20) and `CHAT_REPORTS_PER_HOUR` (default 10) per user.
- Bodies: control and bidi/zero-width characters removed, more than two blank lines collapsed, 1–1000
  characters (also a DB CHECK). Rendered as plain text (no HTML, no link previews).
- Reports and logs never include message pairs or identities; the log records only event id and reason.

Since Phase 12, chat is available only when the event's `allowAnonymousChat` setting is on.
- When the setting is off, conversations are hidden, sending is rejected and the "Chat" tab is not shown.
- Each new message also creates a collapsed `CHAT_MESSAGE` notification. If the sender is the Santa, it shows the persona. See [NOTIFICATIONS.md](NOTIFICATIONS.md).

## 6. Frontend

- `services/stompSocket.ts`: dependency-free STOMP client: token on CONNECT, backoff reconnect (refreshes
  the session after an auth error), reconnect on `online`, heart-beats, shuts down on sign-out.
- `features/chat/ChatPage` (event tab **Chat**, approved participants once matched; unread count in the
  tab label): conversation list with unread badges and connection status, message bubbles with day
  separators and "Seen", optimistic sending with retry (same `clientMessageId`), "Load earlier
  messages", emoji picker, pause/resume, report dialog. History is refetched after a reconnect.

## 7. Limitations

- Single backend instance (in-memory simple broker); a broker relay is needed to scale out.
- The socket is open only while the chat page is shown; elsewhere unread counts refresh on navigation
  (notifications arrive in Phase 12).
- An open connection keeps receiving pushes after its token expires until the next frame or reconnect.
- Report review UI is part of Phase 16.

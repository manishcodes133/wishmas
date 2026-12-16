package com.wishmas.chat;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL for chat. Real user ids are read here for authorization and never mapped into responses. */
@Repository
class ChatStore {

    record ConversationRow(
            UUID id, UUID eventId, UUID runId, UUID santaUserId, UUID recipientUserId, String persona, long lastSeq,
            Instant lastMessageAt, UUID blockedByUserId) {

        boolean isMember(UUID userId) {
            return santaUserId.equals(userId) || recipientUserId.equals(userId);
        }

        ChatDtos.Role roleOf(UUID userId) {
            return santaUserId.equals(userId) ? ChatDtos.Role.SANTA : ChatDtos.Role.RECIPIENT;
        }

        UUID otherThan(UUID userId) {
            return santaUserId.equals(userId) ? recipientUserId : santaUserId;
        }
    }

    record ListRow(ConversationRow conversation, long myLastReadSeq, long otherLastReadSeq, long unread, String lastBody) {}

    record MessageRow(UUID id, long seq, UUID senderUserId, String senderRole, UUID clientMessageId, String body, Instant createdAt) {}

    private static final String CONVERSATION_COLUMNS =
            "c.id, c.event_id, c.run_id, c.santa_user_id, c.recipient_user_id, c.santa_persona, c.last_seq, c.last_message_at, c.blocked_by_user_id";

    private final JdbcTemplate jdbc;

    ChatStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static ConversationRow conversation(ResultSet rs) throws SQLException {
        Timestamp last = rs.getTimestamp(8);
        return new ConversationRow(
                rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), rs.getObject(4, UUID.class),
                rs.getObject(5, UUID.class), rs.getString(6), rs.getLong(7), last == null ? null : last.toInstant(), rs.getObject(9, UUID.class));
    }

    private static MessageRow message(ResultSet rs) throws SQLException {
        return new MessageRow(
                rs.getObject(1, UUID.class), rs.getLong(2), rs.getObject(3, UUID.class), rs.getString(4), rs.getObject(5, UUID.class),
                rs.getString(6), rs.getTimestamp(7).toInstant());
    }

    /** Creates the conversation for an assignment if it does not exist yet (safe under concurrency). */
    void ensureConversation(UUID eventId, UUID runId, UUID santa, UUID recipient) {
        UUID id = UUID.randomUUID();
        int created = jdbc.update("""
                insert into chat_conversations (id, event_id, run_id, santa_user_id, recipient_user_id, santa_persona)
                values (?, ?, ?, ?, ?, ?) on conflict do nothing
                """, id, eventId, runId, santa, recipient, Personas.next());
        if (created > 0) {
            jdbc.update("insert into chat_conversation_members (conversation_id, user_id, role) values (?, ?, 'SANTA'), (?, ?, 'RECIPIENT')",
                    id, santa, id, recipient);
        }
    }

    Optional<ConversationRow> find(UUID conversationId) {
        return jdbc.query("select " + CONVERSATION_COLUMNS + " from chat_conversations c where c.id = ?", (rs, i) -> conversation(rs), conversationId)
                .stream().findFirst();
    }

    /** Locks the conversation row: serializes sequence numbers and duplicate checks per conversation. */
    ConversationRow lock(UUID conversationId) {
        return jdbc.queryForObject("select " + CONVERSATION_COLUMNS + " from chat_conversations c where c.id = ? for update",
                (rs, i) -> conversation(rs), conversationId);
    }

    List<ListRow> forUser(UUID runId, UUID userId) {
        return jdbc.query("select " + CONVERSATION_COLUMNS + """
                , me.last_read_seq, other.last_read_seq,
                  (select count(*) from chat_messages x where x.conversation_id = c.id and x.seq > me.last_read_seq and x.sender_user_id <> me.user_id),
                  (select x.body from chat_messages x where x.conversation_id = c.id order by x.seq desc limit 1)
                from chat_conversations c
                join chat_conversation_members me on me.conversation_id = c.id and me.user_id = ?
                join chat_conversation_members other on other.conversation_id = c.id and other.user_id <> me.user_id
                where c.run_id = ?
                order by me.role desc
                """, (rs, i) -> new ListRow(conversation(rs), rs.getLong(10), rs.getLong(11), rs.getLong(12), rs.getString(13)), userId, runId);
    }

    Optional<ListRow> forUser(UUID conversationId, UUID runId, UUID userId) {
        return forUser(runId, userId).stream().filter(r -> r.conversation().id().equals(conversationId)).findFirst();
    }

    /** Unread messages across the user's conversations of current matchings in events that are still running or recently finished. */
    long unreadTotal(UUID userId) {
        Long total = jdbc.queryForObject("""
                select count(*) from chat_messages x
                join chat_conversation_members me on me.conversation_id = x.conversation_id and me.user_id = ?
                join chat_conversations c on c.id = x.conversation_id
                join matching_runs r on r.id = c.run_id and r.superseded_at is null
                join events e on e.id = c.event_id and e.allow_anonymous_chat and e.status in ('ACTIVE', 'REVEAL_PENDING', 'COMPLETED')
                join memberships m on m.organization_id = e.organization_id and m.user_id = me.user_id and m.status = 'ACTIVE'
                join event_participants p on p.event_id = e.id and p.user_id = me.user_id and p.status = 'APPROVED'
                where x.seq > me.last_read_seq and x.sender_user_id <> me.user_id
                """, Long.class, userId);
        return total == null ? 0 : total;
    }

    Optional<MessageRow> findByClientId(UUID conversationId, UUID senderUserId, UUID clientMessageId) {
        return jdbc.query("""
                select id, seq, sender_user_id, sender_role, client_message_id, body, created_at from chat_messages
                where conversation_id = ? and sender_user_id = ? and client_message_id = ?
                """, (rs, i) -> message(rs), conversationId, senderUserId, clientMessageId).stream().findFirst();
    }

    Optional<MessageRow> findMessage(UUID conversationId, UUID messageId) {
        return jdbc.query("""
                select id, seq, sender_user_id, sender_role, client_message_id, body, created_at from chat_messages
                where conversation_id = ? and id = ?
                """, (rs, i) -> message(rs), conversationId, messageId).stream().findFirst();
    }

    MessageRow insertMessage(UUID conversationId, long seq, UUID sender, String role, UUID clientMessageId, String body, Instant now) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into chat_messages (id, conversation_id, seq, sender_user_id, sender_role, client_message_id, body, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, conversationId, seq, sender, role, clientMessageId, body, Timestamp.from(now));
        jdbc.update("update chat_conversations set last_seq = ?, last_message_at = ? where id = ?", seq, Timestamp.from(now), conversationId);
        markRead(conversationId, sender, seq, now);
        return new MessageRow(id, seq, sender, role, clientMessageId, body, now);
    }

    /** Messages with {@code seq < before} (newest first), at most {@code limit}. */
    List<MessageRow> messagesBefore(UUID conversationId, long before, int limit) {
        return jdbc.query("""
                select id, seq, sender_user_id, sender_role, client_message_id, body, created_at from chat_messages
                where conversation_id = ? and seq < ? order by seq desc limit ?
                """, (rs, i) -> message(rs), conversationId, before, limit);
    }

    /** Moves the read marker forward only. Returns true if it moved. */
    boolean markRead(UUID conversationId, UUID userId, long upToSeq, Instant now) {
        return jdbc.update("""
                update chat_conversation_members set last_read_seq = ?, last_read_at = ?
                where conversation_id = ? and user_id = ? and last_read_seq < ?
                """, upToSeq, Timestamp.from(now), conversationId, userId, upToSeq) > 0;
    }

    void setBlocked(UUID conversationId, UUID blockedBy, Instant now) {
        jdbc.update("update chat_conversations set blocked_by_user_id = ?, blocked_at = ? where id = ?",
                blockedBy, blockedBy == null ? null : Timestamp.from(now), conversationId);
    }

    /** Returns false if this user already reported this message. */
    boolean report(UUID messageId, UUID conversationId, UUID eventId, UUID reporter, String reason, String details) {
        return jdbc.update("""
                insert into chat_message_reports (id, message_id, conversation_id, event_id, reporter_user_id, reason, details)
                values (?, ?, ?, ?, ?, ?, ?) on conflict (message_id, reporter_user_id) do nothing
                """, UUID.randomUUID(), messageId, conversationId, eventId, reporter, reason, details) > 0;
    }
}

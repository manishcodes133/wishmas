package com.wishmas.chat;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Chat request/response shapes. None of them carries a user id, e-mail, avatar or real name of a
 * Santa: the Santa is only ever their persona, the sender only ever a role.
 */
public final class ChatDtos {

    private ChatDtos() {}

    public enum Role { SANTA, RECIPIENT }

    public enum ReportReason { HARASSMENT, INAPPROPRIATE, SPAM, IDENTITY, OTHER }

    public record SendRequest(@NotNull UUID clientMessageId, @NotNull @Size(max = 4000) String body) {}

    public record ReadRequest(long upToSeq) {}

    public record ReportRequest(@NotNull ReportReason reason, @Size(max = 500) String details) {}

    /** STOMP payloads ({@code /app/chat.send}, {@code /app/chat.read}). */
    public record SendFrame(UUID conversationId, UUID clientMessageId, String body) {}

    public record ReadFrame(UUID conversationId, long upToSeq) {}

    public record Message(UUID id, long seq, Role senderRole, boolean mine, String body, Instant createdAt, UUID clientMessageId) {}

    public record MessagePage(List<Message> messages, boolean hasMore) {}

    /**
     * One conversation from the caller's point of view. {@code title} is the persona when the caller
     * is the recipient, and the recipient's name when the caller is the Santa (who already knows it).
     */
    public record Conversation(
            UUID id,
            UUID eventId,
            Role myRole,
            String title,
            String myPersona,
            long lastSeq,
            long myLastReadSeq,
            long otherLastReadSeq,
            long unread,
            String lastMessagePreview,
            Instant lastMessageAt,
            boolean blocked,
            boolean blockedByMe,
            boolean canSend,
            String readOnlyReason) {}

    public record Unread(long total) {}

    /** Pushed to {@code /user/queue/chat}. */
    public record ChatEvent(String type, UUID conversationId, UUID eventId, Message message, Long readUpToSeq, Boolean blocked) {

        static ChatEvent message(UUID conversationId, UUID eventId, Message message) {
            return new ChatEvent("MESSAGE", conversationId, eventId, message, null, null);
        }

        static ChatEvent read(UUID conversationId, UUID eventId, long upTo) {
            return new ChatEvent("READ", conversationId, eventId, null, upTo, null);
        }

        static ChatEvent status(UUID conversationId, UUID eventId, boolean blocked) {
            return new ChatEvent("STATUS", conversationId, eventId, null, null, blocked);
        }
    }

    /** Pushed to {@code /user/queue/errors} when a STOMP frame is refused. */
    public record ChatError(String code, String message, UUID clientMessageId) {}
}

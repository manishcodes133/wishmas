package com.wishmas.chat;

import com.wishmas.chat.ChatDtos.ChatEvent;
import com.wishmas.chat.ChatDtos.Message;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Pushes chat events to the members' own queues ({@code /user/queue/chat}) only after the
 * transaction that stored them has committed. A failed push is not an error: clients refetch
 * history on reconnect.
 */
@Component
class ChatBroadcaster {

    static final String QUEUE = "/queue/chat";
    private static final Logger log = LoggerFactory.getLogger(ChatBroadcaster.class);

    /** A new message, rendered separately for each member ({@code mine} differs). */
    record Outgoing(UUID santaUserId, Message forSanta, UUID recipientUserId, Message forRecipient, UUID conversationId, UUID eventId) {}

    record Direct(UUID userId, ChatEvent event) {}

    private final SimpMessagingTemplate messaging;

    ChatBroadcaster(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener
    public void onMessage(Outgoing outgoing) {
        push(outgoing.santaUserId(), ChatEvent.message(outgoing.conversationId(), outgoing.eventId(), outgoing.forSanta()));
        push(outgoing.recipientUserId(), ChatEvent.message(outgoing.conversationId(), outgoing.eventId(), outgoing.forRecipient()));
    }

    @TransactionalEventListener
    public void onDirect(Direct direct) {
        push(direct.userId(), direct.event());
    }

    private void push(UUID userId, ChatEvent event) {
        try {
            messaging.convertAndSendToUser(userId.toString(), QUEUE, event);
        } catch (RuntimeException ex) {
            log.warn("Chat push failed: {}", ex.getClass().getSimpleName());
        }
    }
}

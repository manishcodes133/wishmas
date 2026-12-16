package com.wishmas.chat;

import com.wishmas.chat.ChatDtos.ChatError;
import com.wishmas.chat.ChatDtos.ReadFrame;
import com.wishmas.chat.ChatDtos.SendFrame;
import com.wishmas.common.exception.ApiException;
import java.security.Principal;
import java.util.UUID;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

/**
 * STOMP application destinations. The session was authenticated on CONNECT; ChatService re-checks
 * conversation membership for every frame. Failures go to the sender's {@code /user/queue/errors}.
 */
@Controller
class ChatSocketController {

    static final String ERRORS = "/queue/errors";

    private final ChatService chat;
    private final SimpMessagingTemplate messaging;

    ChatSocketController(ChatService chat, SimpMessagingTemplate messaging) {
        this.chat = chat;
        this.messaging = messaging;
    }

    @MessageMapping("/chat.send")
    void send(@Payload SendFrame frame, Principal principal) {
        UUID userId = UUID.fromString(principal.getName());
        try {
            if (frame == null || frame.conversationId() == null) {
                throw new com.wishmas.common.exception.FieldValidationException("conversationId", "is required");
            }
            chat.send(frame.conversationId(), userId, frame.clientMessageId(), frame.body());
        } catch (ApiException ex) {
            messaging.convertAndSendToUser(userId.toString(), ERRORS,
                    new ChatError(ex.code().name(), ex.getMessage(), frame == null ? null : frame.clientMessageId()));
        }
    }

    @MessageMapping("/chat.read")
    void read(@Payload ReadFrame frame, Principal principal) {
        UUID userId = UUID.fromString(principal.getName());
        try {
            if (frame != null && frame.conversationId() != null) {
                chat.markRead(frame.conversationId(), userId, frame.upToSeq());
            }
        } catch (ApiException ex) {
            messaging.convertAndSendToUser(userId.toString(), ERRORS, new ChatError(ex.code().name(), ex.getMessage(), null));
        }
    }
}

package com.wishmas.chat;

import com.wishmas.chat.ChatDtos.Conversation;
import com.wishmas.chat.ChatDtos.Message;
import com.wishmas.chat.ChatDtos.MessagePage;
import com.wishmas.chat.ChatDtos.ReadRequest;
import com.wishmas.chat.ChatDtos.ReportRequest;
import com.wishmas.chat.ChatDtos.SendRequest;
import com.wishmas.chat.ChatDtos.Unread;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Chat", description = "Anonymous Santa ↔ recipient conversations. Real-time delivery: STOMP /user/queue/chat (see docs/CHAT.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class ChatController {

    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @GetMapping("/api/v1/events/{eventId}/chats")
    @Operation(summary = "The caller's conversations in this event (as Santa and as recipient). Created on first access")
    public ResponseEntity<List<Conversation>> conversations(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(chat.conversations(eventId, CurrentUser.id(jwt)));
    }

    @GetMapping("/api/v1/chats/unread")
    @Operation(summary = "Unread messages across all current conversations")
    public Unread unread(@AuthenticationPrincipal Jwt jwt) {
        return new Unread(chat.unreadTotal(CurrentUser.id(jwt)));
    }

    @GetMapping("/api/v1/chats/{conversationId}")
    public ResponseEntity<Conversation> conversation(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID conversationId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(chat.conversation(conversationId, CurrentUser.id(jwt)));
    }

    @GetMapping("/api/v1/chats/{conversationId}/messages")
    @Operation(summary = "History, newest page first; pass before=<seq> for older messages")
    public ResponseEntity<MessagePage> messages(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID conversationId,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "30") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(chat.messages(conversationId, CurrentUser.id(jwt), before, size));
    }

    @PostMapping("/api/v1/chats/{conversationId}/messages")
    @Operation(summary = "Send a message. Idempotent per clientMessageId")
    public Message send(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID conversationId, @Valid @RequestBody SendRequest request) {
        return chat.send(conversationId, CurrentUser.id(jwt), request.clientMessageId(), request.body());
    }

    @PutMapping("/api/v1/chats/{conversationId}/read")
    @Operation(summary = "Mark messages up to a sequence number as read (moves forward only)")
    public Conversation read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID conversationId, @RequestBody ReadRequest request) {
        return chat.markRead(conversationId, CurrentUser.id(jwt), request.upToSeq());
    }

    @PostMapping("/api/v1/chats/{conversationId}/block")
    @Operation(summary = "Pause the conversation (either member)")
    public Conversation block(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID conversationId) {
        return chat.setBlocked(conversationId, CurrentUser.id(jwt), true);
    }

    @DeleteMapping("/api/v1/chats/{conversationId}/block")
    @Operation(summary = "Resume a conversation you paused")
    public Conversation unblock(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID conversationId) {
        return chat.setBlocked(conversationId, CurrentUser.id(jwt), false);
    }

    @PostMapping("/api/v1/chats/{conversationId}/messages/{messageId}/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Report the other member's message to moderation")
    public void report(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID conversationId,
            @PathVariable UUID messageId,
            @Valid @RequestBody ReportRequest request) {
        chat.report(conversationId, messageId, CurrentUser.id(jwt), request);
    }
}

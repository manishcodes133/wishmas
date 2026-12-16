package com.wishmas.security;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import com.wishmas.users.UserRepository;

/**
 * Authenticates STOMP sessions and authorizes every inbound frame.
 *
 * <ul>
 *   <li>CONNECT must carry {@code Authorization: Bearer <access token>} as a STOMP header (browsers
 *       cannot set headers on the WebSocket handshake, so the handshake itself is public and carries
 *       no credential). The token is verified with the same decoder as REST requests.
 *   <li>Every later frame needs an authenticated session whose token has not expired; an expired
 *       session gets an ERROR frame and the client reconnects with a fresh token.
 *   <li>SUBSCRIBE is allowed only to the caller's own user queues. Conversation messages are routed
 *       by the server to the two members' queues, so no one can subscribe to a conversation directly.
 *   <li>SEND is allowed only to application destinations ({@code /app/**}), which re-check membership.
 * </ul>
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    static final Set<String> ALLOWED_SUBSCRIPTIONS = Set.of("/user/queue/chat", "/user/queue/errors", "/user/queue/notifications");
    private static final String EXPIRES_AT = "wishmas.expiresAt";

    private final JwtDecoder decoder;
    private final UserRepository users;

    public StompAuthChannelInterceptor(JwtDecoder decoder, UserRepository users) {
        this.decoder = decoder;
        this.users = users;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // heartbeats
        }
        StompCommand command = accessor.getCommand();
        switch (command) {
            case CONNECT, STOMP -> authenticate(accessor);
            case DISCONNECT -> {
                return message;
            }
            case SUBSCRIBE -> {
                requireSession(accessor);
                if (!ALLOWED_SUBSCRIPTIONS.contains(accessor.getDestination())) {
                    throw new MessageDeliveryException("Subscription not allowed");
                }
            }
            case SEND -> {
                requireSession(accessor);
                // A suspended account cannot keep using a socket opened before the suspension.
                if (accessor.getUser() instanceof JwtAuthenticationToken token && !users.isActiveById(CurrentUser.id(token.getToken()))) {
                    throw new MessageDeliveryException("Account suspended");
                }
                String destination = accessor.getDestination();
                if (destination == null || !destination.startsWith("/app/")) {
                    throw new MessageDeliveryException("Destination not allowed");
                }
            }
            default -> requireSession(accessor);
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new MessageDeliveryException("Authentication required");
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(header.substring(7).trim());
        } catch (JwtException ex) {
            throw new MessageDeliveryException("Invalid or expired token");
        }
        if (!users.isActiveById(CurrentUser.id(jwt))) {
            throw new MessageDeliveryException("Account suspended");
        }
        accessor.setUser(new JwtAuthenticationToken(jwt));
        Map<String, Object> attributes = accessor.getSessionAttributes();
        if (attributes != null && jwt.getExpiresAt() != null) {
            attributes.put(EXPIRES_AT, jwt.getExpiresAt());
        }
    }

    private static void requireSession(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof JwtAuthenticationToken)) {
            throw new MessageDeliveryException("Authentication required");
        }
        Map<String, Object> attributes = accessor.getSessionAttributes();
        Object expiresAt = attributes == null ? null : attributes.get(EXPIRES_AT);
        if (expiresAt instanceof Instant instant && Instant.now().isAfter(instant)) {
            throw new MessageDeliveryException("Session expired");
        }
    }
}

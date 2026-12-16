package com.wishmas.chat;

import com.wishmas.chat.ChatDtos.ChatEvent;
import com.wishmas.chat.ChatDtos.Conversation;
import com.wishmas.chat.ChatDtos.Message;
import com.wishmas.chat.ChatDtos.MessagePage;
import com.wishmas.chat.ChatDtos.ReportRequest;
import com.wishmas.chat.ChatDtos.Role;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.reveal.RevealPolicy;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.matching.AssignmentService;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import com.wishmas.notifications.Notifier;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Anonymous Santa ↔ recipient conversations. Every call re-checks that the caller is one of the two
 * members of a conversation of the event's <em>current</em> matching, is still an approved participant
 * and can still see the event. Anything else is a 404, so conversation ids reveal nothing.
 * Messages are stored first; the real-time push happens after commit ({@link ChatBroadcaster}).
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    static final int MAX_LENGTH = 1000;
    private static final int MAX_PAGE = 50;
    private static final Set<EventStatus> READABLE = EnumSet.of(EventStatus.ACTIVE, EventStatus.REVEAL_PENDING, EventStatus.COMPLETED);
    private static final Set<EventStatus> WRITABLE = EnumSet.of(EventStatus.ACTIVE, EventStatus.REVEAL_PENDING);
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}&&[^\\n\\t]]|[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069]");
    private static final Pattern MANY_NEWLINES = Pattern.compile("\\n{3,}");

    private final ChatStore store;
    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final AssignmentService assignments;
    private final UserRepository users;
    private final RateLimiter limiter;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;
    private final Notifier notifier;
    private final RevealPolicy reveal;
    private final int messagesPerMinute;
    private final int reportsPerHour;

    ChatService(
            ChatStore store,
            EventRepository events,
            EventAccess access,
            EventParticipantRepository participants,
            AssignmentService assignments,
            UserRepository users,
            RateLimiter limiter,
            ApplicationEventPublisher publisher,
            Clock clock,
            Notifier notifier,
            RevealPolicy reveal,
            @Value("${wishmas.chat.messages-per-minute:20}") int messagesPerMinute,
            @Value("${wishmas.chat.reports-per-hour:10}") int reportsPerHour) {
        this.store = store;
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.assignments = assignments;
        this.users = users;
        this.limiter = limiter;
        this.publisher = publisher;
        this.clock = clock;
        this.notifier = notifier;
        this.reveal = reveal;
        this.messagesPerMinute = messagesPerMinute;
        this.reportsPerHour = reportsPerHour;
    }

    /** Context of an authorized member. */
    private record Member(ChatStore.ConversationRow conversation, Event event, Role role, boolean organizationActive, RevealPolicy.PostReveal postReveal) {

        Optional<String> readOnlyReason() {
            boolean afterReveal = event.getStatus() == EventStatus.COMPLETED;
            if (!WRITABLE.contains(event.getStatus()) && !(afterReveal && postReveal.chatWritable())) {
                return Optional.of(afterReveal && postReveal.archived()
                        ? "This event is archived, so the chat is read-only."
                        : "This event has finished, so the chat is read-only.");
            }
            if (!organizationActive) {
                return Optional.of("This organization is read-only at the moment.");
            }
            if (conversation.blockedByUserId() != null) {
                return Optional.of("This conversation is paused.");
            }
            return Optional.empty();
        }
    }

    // ------------------------------------------------------------------ reads

    @Transactional
    public List<Conversation> conversations(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        if (!event.isAllowAnonymousChat() || !READABLE.contains(event.getStatus()) || !isApproved(eventId, userId)) {
            return List.of();
        }
        Optional<UUID> run = assignments.activeRunId(eventId);
        if (run.isEmpty()) {
            return List.of();
        }
        assignments.recipientOf(eventId, userId).ifPresent(r -> store.ensureConversation(eventId, run.get(), userId, r));
        assignments.giverOf(eventId, userId).ifPresent(g -> store.ensureConversation(eventId, run.get(), g, userId));
        List<Conversation> result = new ArrayList<>();
        RevealPolicy.PostReveal postReveal = reveal.postReveal(eventId);
        for (ChatStore.ListRow row : store.forUser(run.get(), userId)) {
            result.add(view(row, new Member(row.conversation(), event, row.conversation().roleOf(userId), context.organizationActive(), postReveal), userId));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Conversation conversation(UUID conversationId, UUID userId) {
        Member member = member(conversationId, userId);
        ChatStore.ListRow row = store.forUser(conversationId, member.conversation().runId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation"));
        return view(row, member, userId);
    }

    @Transactional(readOnly = true)
    public MessagePage messages(UUID conversationId, UUID userId, Long beforeSeq, int size) {
        Member member = member(conversationId, userId);
        int limit = Math.min(MAX_PAGE, Math.max(1, size));
        long before = beforeSeq == null || beforeSeq <= 0 ? Long.MAX_VALUE : beforeSeq;
        List<ChatStore.MessageRow> rows = new ArrayList<>(store.messagesBefore(conversationId, before, limit + 1));
        boolean hasMore = rows.size() > limit;
        if (hasMore) {
            rows.removeLast();
        }
        rows.sort(Comparator.comparingLong(ChatStore.MessageRow::seq));
        return new MessagePage(rows.stream().map(r -> toMessage(r, userId)).toList(), hasMore);
    }

    @Transactional(readOnly = true)
    public long unreadTotal(UUID userId) {
        return store.unreadTotal(userId);
    }

    // ------------------------------------------------------------------ writes

    /** Idempotent per {@code clientMessageId}: a retried submission returns the stored message. */
    @Transactional
    public Message send(UUID conversationId, UUID userId, UUID clientMessageId, String rawBody) {
        if (clientMessageId == null) {
            throw new FieldValidationException("clientMessageId", "is required");
        }
        String body = clean(rawBody);
        Member member = member(conversationId, userId);
        ChatStore.ConversationRow locked = store.lock(conversationId);
        Optional<ChatStore.MessageRow> existing = store.findByClientId(conversationId, userId, clientMessageId);
        if (existing.isPresent()) {
            return toMessage(existing.get(), userId);
        }
        Member current = new Member(locked, member.event(), member.role(), member.organizationActive(), member.postReveal());
        current.readOnlyReason().ifPresent(reason -> {
            throw new BusinessRuleException(reason);
        });
        limiter.hit("chat:send", userId.toString(), messagesPerMinute, Duration.ofMinutes(1));
        ChatStore.MessageRow row = store.insertMessage(conversationId, locked.lastSeq() + 1, userId, member.role().name(), clientMessageId, body, Instant.now(clock));
        boolean fromSanta = member.role() == Role.SANTA;
        String senderLabel = fromSanta && !member.postReveal().chatIdentified()
                ? locked.persona()
                : users.findById(userId).map(ChatService::nameOf).orElse(fromSanta ? locked.persona() : "Your recipient");
        notifier.chatMessage(locked.eventId(), conversationId, locked.otherThan(userId), fromSanta, senderLabel);
        publisher.publishEvent(new ChatBroadcaster.Outgoing(locked.santaUserId(), toMessage(row, locked.santaUserId()), locked.recipientUserId(),
                toMessage(row, locked.recipientUserId()), conversationId, locked.eventId()));
        return toMessage(row, userId);
    }

    @Transactional
    public Conversation markRead(UUID conversationId, UUID userId, long upToSeq) {
        Member member = member(conversationId, userId);
        long target = Math.min(Math.max(0, upToSeq), member.conversation().lastSeq());
        if (store.markRead(conversationId, userId, target, Instant.now(clock))) {
            UUID other = member.conversation().otherThan(userId);
            publisher.publishEvent(new ChatBroadcaster.Direct(other, ChatEvent.read(conversationId, member.conversation().eventId(), target)));
        }
        return conversation(conversationId, userId);
    }

    /** Either member may pause the conversation; only the one who paused it can resume it. */
    @Transactional
    public Conversation setBlocked(UUID conversationId, UUID userId, boolean blocked) {
        member(conversationId, userId);
        ChatStore.ConversationRow locked = store.lock(conversationId);
        if (blocked) {
            if (locked.blockedByUserId() != null) {
                return conversation(conversationId, userId);
            }
            store.setBlocked(conversationId, userId, Instant.now(clock));
        } else {
            if (locked.blockedByUserId() == null) {
                return conversation(conversationId, userId);
            }
            if (!locked.blockedByUserId().equals(userId)) {
                throw new ConflictException("Only the person who paused this conversation can resume it");
            }
            store.setBlocked(conversationId, null, Instant.now(clock));
        }
        ChatEvent event = ChatEvent.status(conversationId, locked.eventId(), blocked);
        publisher.publishEvent(new ChatBroadcaster.Direct(locked.santaUserId(), event));
        publisher.publishEvent(new ChatBroadcaster.Direct(locked.recipientUserId(), event));
        return conversation(conversationId, userId);
    }

    /** Reports go to moderation (Phase 16). The report row references the conversation, never the pair, in any response. */
    @Transactional
    public void report(UUID conversationId, UUID messageId, UUID userId, ReportRequest request) {
        Member member = member(conversationId, userId);
        ChatStore.MessageRow message = store.findMessage(conversationId, messageId).orElseThrow(() -> new ResourceNotFoundException("Message"));
        if (message.senderUserId().equals(userId)) {
            throw new BusinessRuleException("You can’t report your own message");
        }
        limiter.hit("chat:report", userId.toString(), reportsPerHour, Duration.ofHours(1));
        String details = request.details() == null || request.details().isBlank() ? null : CONTROL.matcher(request.details().trim()).replaceAll("");
        if (!store.report(messageId, conversationId, member.conversation().eventId(), userId, request.reason().name(), details)) {
            throw new ConflictException("You have already reported this message");
        }
        log.info("Chat message reported in event {} (reason {})", member.conversation().eventId(), request.reason());
    }

    // ------------------------------------------------------------------ helpers

    private Member member(UUID conversationId, UUID userId) {
        ChatStore.ConversationRow conversation = store.find(conversationId)
                .filter(c -> c.isMember(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Conversation"));
        Event event = events.findById(conversation.eventId()).orElseThrow(() -> new ResourceNotFoundException("Conversation"));
        EventAccess.Context context;
        try {
            context = access.view(event, userId);
        } catch (RuntimeException ex) {
            throw new ResourceNotFoundException("Conversation");
        }
        boolean current = assignments.activeRunId(event.getId()).map(conversation.runId()::equals).orElse(false);
        if (!current || !event.isAllowAnonymousChat() || !READABLE.contains(event.getStatus()) || !isApproved(event.getId(), userId)) {
            throw new ResourceNotFoundException("Conversation");
        }
        return new Member(conversation, event, conversation.roleOf(userId), context.organizationActive(), reveal.postReveal(event.getId()));
    }

    private boolean isApproved(UUID eventId, UUID userId) {
        return participants.findByEventIdAndUserId(eventId, userId).map(p -> p.getStatus() == ParticipantStatus.APPROVED).orElse(false);
    }

    private Conversation view(ChatStore.ListRow row, Member member, UUID userId) {
        ChatStore.ConversationRow c = row.conversation();
        boolean santa = member.role() == Role.SANTA;
        // After an identified reveal the recipient sees their Santa's real name (they have just been told it).
        String title = santa
                ? users.findById(c.recipientUserId()).map(ChatService::nameOf).orElse("Your recipient")
                : member.postReveal().chatIdentified()
                        ? users.findById(c.santaUserId()).map(ChatService::nameOf).orElse(c.persona())
                        : c.persona();
        String preview = row.lastBody() == null ? null : row.lastBody().length() > 80 ? row.lastBody().substring(0, 80) + "…" : row.lastBody();
        Optional<String> readOnly = member.readOnlyReason();
        return new Conversation(
                c.id(),
                c.eventId(),
                member.role(),
                title,
                santa ? c.persona() : null,
                c.lastSeq(),
                row.myLastReadSeq(),
                row.otherLastReadSeq(),
                row.unread(),
                preview,
                c.lastMessageAt(),
                c.blockedByUserId() != null,
                userId.equals(c.blockedByUserId()),
                readOnly.isEmpty(),
                readOnly.orElse(null));
    }

    private static Message toMessage(ChatStore.MessageRow row, UUID viewer) {
        boolean mine = row.senderUserId().equals(viewer);
        return new Message(row.id(), row.seq(), Role.valueOf(row.senderRole()), mine, row.body(), row.createdAt(), mine ? row.clientMessageId() : null);
    }

    static String clean(String raw) {
        if (raw == null) {
            throw new FieldValidationException("body", "Write a message first");
        }
        String body = CONTROL.matcher(raw.replace("\r\n", "\n").replace('\r', '\n')).replaceAll("");
        body = MANY_NEWLINES.matcher(body).replaceAll("\n\n").strip();
        if (body.isEmpty()) {
            throw new FieldValidationException("body", "Write a message first");
        }
        if (body.codePointCount(0, body.length()) > MAX_LENGTH) {
            throw new FieldValidationException("body", "Messages can be at most " + MAX_LENGTH + " characters");
        }
        return body;
    }

    private static String nameOf(User user) {
        return user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getFullName();
    }
}

package com.wishmas.matching;

import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.matching.MatchingDtos.MyAssignment;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import com.wishmas.users.UserRepository;
import com.wishmas.wishlists.RecipientWishlistService;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The restricted read path for assignments. A participant can learn exactly one thing: whom
 * <em>they</em> give to. Other modules that need to route something to a person's Secret Santa or
 * recipient (chat, gift tracking, reveal) use {@link #recipientOf} / {@link #giverOf} and must never
 * pass the result to anyone but the person it concerns. Nothing here logs a pair.
 */
@Service
public class AssignmentService {

    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final MatchingStore store;
    private final UserRepository users;
    private final RecipientWishlistService wishlists;

    AssignmentService(
            EventRepository events,
            EventAccess access,
            EventParticipantRepository participants,
            MatchingStore store,
            UserRepository users,
            RecipientWishlistService wishlists) {
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.store = store;
        this.users = users;
        this.wishlists = wishlists;
    }

    @Transactional(readOnly = true)
    public MyAssignment mine(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.view(event, userId);
        boolean participating = participants.findByEventIdAndUserId(eventId, userId)
                .map(p -> p.getStatus() == ParticipantStatus.APPROVED)
                .orElse(false);
        Optional<MatchingStore.Run> run = store.activeRun(eventId);
        if (!participating || run.isEmpty() || event.getStatus() == EventStatus.CANCELLED) {
            return new MyAssignment(run.isPresent(), participating, null, null, null, false);
        }
        Optional<UUID> recipient = store.recipientOf(eventId, userId);
        if (recipient.isEmpty()) {
            // Joined after matching (not part of this run).
            return new MyAssignment(true, true, null, null, null, false);
        }
        String name = users.findById(recipient.get()).map(MatchingService::nameOf).orElse("A participant");
        return new MyAssignment(
                true, true, name, wishlists.forRecipient(eventId, recipient.get()).orElse(null), run.get().executedAt(), run.get().runNumber() > 1);
    }

    /** Restricted: the user the given participant gives to, if matched. Never expose to anyone else. */
    public Optional<UUID> recipientOf(UUID eventId, UUID giverUserId) {
        return store.recipientOf(eventId, giverUserId);
    }

    /** Restricted: the Secret Santa of the given participant, if matched. Never expose to anyone else. */
    public Optional<UUID> giverOf(UUID eventId, UUID receiverUserId) {
        return store.giverOf(eventId, receiverUserId);
    }

    /** A current assignment. Restricted like {@link #recipientOf}: only for the giver's own use. */
    public record CurrentAssignment(UUID assignmentId, UUID runId, UUID giverUserId, UUID receiverUserId) {}

    public Optional<CurrentAssignment> assignmentOfGiver(UUID eventId, UUID giverUserId) {
        return store.assignment(eventId, "giver_user_id", giverUserId);
    }

    public Optional<CurrentAssignment> assignmentOfReceiver(UUID eventId, UUID receiverUserId) {
        return store.assignment(eventId, "receiver_user_id", receiverUserId);
    }

    /** The id of the event's current matching run, if matched. Conversations and gifts are tied to it. */
    public Optional<UUID> activeRunId(UUID eventId) {
        return store.activeRun(eventId).map(MatchingStore.Run::id);
    }

    public boolean isMatched(UUID eventId) {
        return store.activeRun(eventId).isPresent();
    }
}

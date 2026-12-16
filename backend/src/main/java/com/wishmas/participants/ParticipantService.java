package com.wishmas.participants;

import com.wishmas.auth.TokenGenerator;
import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.participants.ParticipantDtos.Eligibility;
import com.wishmas.participants.ParticipantDtos.JoinLinkCreated;
import com.wishmas.participants.ParticipantDtos.JoinLinkStatus;
import com.wishmas.participants.ParticipantDtos.MyEvent;
import com.wishmas.participants.ParticipantDtos.MyParticipation;
import com.wishmas.participants.ParticipantDtos.ParticipantView;
import com.wishmas.participants.ParticipantDtos.Summary;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.wishmas.notifications.Notifier;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Event registration. Every change locks the event row first, so capacity checks and status changes
 * for one event are serialized (no overbooking, no double registration); the unique (event, user)
 * constraint is the last line of defence against duplicates.
 *
 * <p>Approved and pending participants both hold a seat, so approving a request never exceeds the
 * limit. Registration is possible while registration is open, or after it closed when late
 * registration is allowed and matching is not yet due. Only organization members take part;
 * non-members first join the organization (organization invitations).
 */
@Service
public class ParticipantService {

    static final Set<ParticipantStatus> HOLDING = EnumSet.of(ParticipantStatus.APPROVED, ParticipantStatus.PENDING_APPROVAL);
    private static final Set<EventStatus> PUBLISHED_BEFORE_MATCHING =
            EnumSet.of(EventStatus.UPCOMING, EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED);

    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final ParticipantActionRepository actions;
    private final MembershipRepository memberships;
    private final UserRepository users;
    private final Clock clock;
    private final Notifier notifier;

    ParticipantService(
            EventRepository events,
            EventAccess access,
            EventParticipantRepository participants,
            ParticipantActionRepository actions,
            MembershipRepository memberships,
            UserRepository users,
            Clock clock,
            Notifier notifier) {
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.actions = actions;
        this.memberships = memberships;
        this.users = users;
        this.clock = clock;
        this.notifier = notifier;
    }

    // ------------------------------------------------------------------ participant actions

    @Transactional
    public MyParticipation join(UUID eventId, UUID userId, String linkToken) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        Instant now = Instant.now(clock);
        EventParticipant existing = participants.findByEventIdAndUserId(eventId, userId).orElse(null);

        boolean viaLink = linkToken != null && !linkToken.isBlank();
        if (viaLink && !linkMatches(event, linkToken)) {
            throw new BusinessRuleException("This join link is no longer valid. Ask an organizer for a new one.");
        }
        Eligibility eligibility = eligibility(context, existing, viaLink, now);
        if (!eligibility.canJoin()) {
            if (existing != null && existing.getStatus().isActive()) {
                throw new ConflictException(eligibility.reason());
            }
            if (eligibility.linkRequired()) {
                throw new ApiException(ErrorCode.ACCESS_DENIED, eligibility.reason());
            }
            throw new BusinessRuleException(eligibility.reason());
        }

        EventParticipant participant = existing != null ? existing : new EventParticipant(eventId, userId);
        boolean needsApproval = event.isRequireOrganizerApproval();
        participant.register(viaLink ? ParticipantSource.LINK : ParticipantSource.SELF, needsApproval, null, now);
        participants.saveAndFlush(participant);
        record(participant, needsApproval ? ParticipantAction.Type.REQUESTED : ParticipantAction.Type.JOINED, userId, null, now);
        return me(context, participant, now);
    }

    @Transactional
    public MyParticipation leave(UUID eventId, UUID userId) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        EventParticipant participant = participants.findByEventIdAndUserId(eventId, userId)
                .filter(p -> p.getStatus().isActive())
                .orElseThrow(() -> new ConflictException("You are not registered for this event"));
        String blocked = leaveBlockedReason(event, participant);
        if (blocked != null) {
            throw new BusinessRuleException(blocked);
        }
        Instant now = Instant.now(clock);
        participant.withdraw(now);
        participants.saveAndFlush(participant);
        record(participant, ParticipantAction.Type.WITHDREW, userId, null, now);
        return me(context, participant, now);
    }

    @Transactional
    public MyParticipation completeOnboarding(UUID eventId, UUID userId) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        EventParticipant participant = participants.findByEventIdAndUserId(eventId, userId)
                .filter(p -> p.getStatus() == ParticipantStatus.APPROVED)
                .orElseThrow(() -> new ConflictException("Only confirmed participants can complete onboarding"));
        Instant now = Instant.now(clock);
        if (participant.getOnboardingCompletedAt() == null) {
            participant.completeOnboarding(now);
            participants.saveAndFlush(participant);
            record(participant, ParticipantAction.Type.ONBOARDED, userId, null, now);
        }
        return me(context, participant, now);
    }

    @Transactional(readOnly = true)
    public MyParticipation me(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        return me(context, participants.findByEventIdAndUserId(eventId, userId).orElse(null), Instant.now(clock));
    }

    @Transactional(readOnly = true)
    public PageResponse<MyEvent> myEvents(UUID userId, String scope, int page, int size) {
        Set<ParticipantStatus> statuses = switch (scope == null ? "active" : scope) {
            case "all" -> EnumSet.allOf(ParticipantStatus.class);
            case "active" -> HOLDING;
            default -> throw new FieldValidationException("scope", "must be active or all");
        };
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(Sort.Direction.DESC, "registeredAt"));
        return PageResponse.from(participants.findMine(userId, statuses, pageable), row -> new MyEvent(
                row.event().getId(),
                row.event().getName(),
                row.event().getType(),
                row.event().getStatus(),
                row.event().getCoverImageUrl(),
                row.event().getTimeZone(),
                row.event().getOrganizationId(),
                row.organizationName(),
                row.event().getGiftExchangeAt(),
                row.participant().getStatus(),
                row.participant().getOnboardingCompletedAt() != null,
                row.participant().getRegisteredAt()));
    }

    // ------------------------------------------------------------------ organizer actions

    @Transactional
    public ParticipantView approve(UUID eventId, UUID participantId, UUID organizerId) {
        Event event = lockForOrganizer(eventId, organizerId);
        requireBeforeMatching(event);
        EventParticipant participant = find(eventId, participantId);
        if (participant.getStatus() != ParticipantStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only pending registrations can be approved");
        }
        Instant now = Instant.now(clock);
        participant.approve(organizerId, now);
        participants.saveAndFlush(participant);
        record(participant, ParticipantAction.Type.APPROVED, organizerId, null, now);
        return view(participant);
    }

    @Transactional
    public ParticipantView reject(UUID eventId, UUID participantId, UUID organizerId, String reason) {
        Event event = lockForOrganizer(eventId, organizerId);
        requireBeforeMatching(event);
        EventParticipant participant = find(eventId, participantId);
        if (participant.getStatus() != ParticipantStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only pending registrations can be rejected");
        }
        Instant now = Instant.now(clock);
        participant.reject(organizerId, blankToNull(reason), now);
        participants.saveAndFlush(participant);
        record(participant, ParticipantAction.Type.REJECTED, organizerId, blankToNull(reason), now);
        return view(participant);
    }

    @Transactional
    public ParticipantView remove(UUID eventId, UUID participantId, UUID organizerId, String reason) {
        Event event = lockForOrganizer(eventId, organizerId);
        requireBeforeMatching(event);
        EventParticipant participant = find(eventId, participantId);
        if (!participant.getStatus().isActive()) {
            throw new ConflictException("This person is not currently taking part");
        }
        Instant now = Instant.now(clock);
        participant.remove(organizerId, blankToNull(reason), now);
        participants.saveAndFlush(participant);
        record(participant, ParticipantAction.Type.REMOVED, organizerId, blankToNull(reason), now);
        return view(participant);
    }

    /** Organizers add an active organization member directly (approved). Capacity still applies. */
    @Transactional
    public ParticipantView add(UUID eventId, UUID userId, UUID organizerId) {
        Event event = lockForOrganizer(eventId, organizerId);
        requireBeforeMatching(event);
        memberships.findByOrganizationIdAndUserId(event.getOrganizationId(), userId)
                .filter(Membership::isActive)
                .orElseThrow(() -> new FieldValidationException("userId", "Only active members of this organization can be added"));
        EventParticipant participant = participants.findByEventIdAndUserId(eventId, userId).orElse(null);
        if (participant != null && participant.getStatus() == ParticipantStatus.APPROVED) {
            throw new ConflictException("This member is already taking part");
        }
        if (participant != null && participant.getStatus() == ParticipantStatus.PENDING_APPROVAL) {
            throw new ConflictException("This member is waiting for approval. Approve their request instead");
        }
        if (!hasSpot(event)) {
            throw new BusinessRuleException("The event is full (" + event.getParticipantLimit() + " participants)");
        }
        Instant now = Instant.now(clock);
        EventParticipant target = participant != null ? participant : new EventParticipant(eventId, userId);
        target.register(ParticipantSource.ORGANIZER, false, organizerId, now);
        participants.saveAndFlush(target);
        record(target, ParticipantAction.Type.ADDED, organizerId, null, now);
        return view(target);
    }

    @Transactional(readOnly = true)
    public PageResponse<ParticipantView> list(UUID eventId, UUID userId, String status, String search, int page, int size) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        boolean organizer = context.isOrganizer();
        Set<ParticipantStatus> statuses;
        if (organizer) {
            statuses = parseStatus(status);
        } else {
            // Confirmed participants may see who else takes part (names only); nobody else sees the list.
            boolean confirmed = participants.findByEventIdAndUserId(eventId, userId)
                    .map(p -> p.getStatus() == ParticipantStatus.APPROVED)
                    .orElse(false);
            if (!confirmed) {
                throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers and confirmed participants can see who is taking part");
            }
            statuses = EnumSet.of(ParticipantStatus.APPROVED);
        }
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(Sort.Direction.ASC, "registeredAt"));
        return PageResponse.from(participants.search(eventId, statuses, likePattern(search), pageable), row -> {
            ParticipantView full = view(row.participant(), row.name());
            return organizer
                    ? full
                    : new ParticipantView(full.id(), full.userId(), full.name(), full.status(), full.source(), full.registeredAt(),
                            null, null, null, null, null, false);
        });
    }

    @Transactional(readOnly = true)
    public Summary summary(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        Map<ParticipantStatus, Long> counts = counts(eventId);
        long approved = counts.get(ParticipantStatus.APPROVED);
        long holding = approved + counts.get(ParticipantStatus.PENDING_APPROVAL);
        Integer limit = event.getParticipantLimit();
        boolean organizer = context.isOrganizer();
        return new Summary(
                approved,
                organizer ? counts.get(ParticipantStatus.PENDING_APPROVAL) : null,
                organizer ? counts.get(ParticipantStatus.REJECTED) : null,
                organizer ? counts.get(ParticipantStatus.WITHDRAWN) : null,
                organizer ? counts.get(ParticipantStatus.REMOVED) : null,
                organizer ? participants.countOnboardingIncomplete(eventId) : null,
                limit,
                event.getMinimumParticipants(),
                approved >= event.getMinimumParticipants(),
                limit == null ? null : (int) Math.max(0, limit - holding));
    }

    // ------------------------------------------------------------------ join link

    @Transactional(readOnly = true)
    public JoinLinkStatus joinLink(UUID eventId, UUID organizerId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.organizer(event, organizerId);
        return new JoinLinkStatus(event.getJoinLinkTokenHash() != null, event.getJoinLinkCreatedAt());
    }

    /** Creates a new link; any earlier link stops working. The raw token is returned only now. */
    @Transactional
    public JoinLinkCreated createJoinLink(UUID eventId, UUID organizerId) {
        Event event = lockForOrganizer(eventId, organizerId);
        if (event.getStatus().isTerminal() || event.getStatus().isMatchingOrLater()) {
            throw new BusinessRuleException("Join links are only available before matching");
        }
        String token = TokenGenerator.newToken();
        Instant now = Instant.now(clock);
        event.setJoinLink(TokenGenerator.hash(token), now);
        events.saveAndFlush(event);
        return new JoinLinkCreated(token, now);
    }

    @Transactional
    public void disableJoinLink(UUID eventId, UUID organizerId) {
        Event event = lockForOrganizer(eventId, organizerId);
        event.setJoinLink(null, null);
        events.saveAndFlush(event);
    }

    // ------------------------------------------------------------------ rules

    private MyParticipation me(EventAccess.Context context, EventParticipant participant, Instant now) {
        Event event = context.event();
        boolean canLeave = participant != null && participant.getStatus().isActive() && leaveBlockedReason(event, participant) == null;
        boolean canOnboard = participant != null
                && participant.getStatus() == ParticipantStatus.APPROVED
                && participant.getOnboardingCompletedAt() == null;
        return new MyParticipation(participant == null ? null : view(participant), eligibility(context, participant, false, now), canLeave, canOnboard);
    }

    /** Whether the user may register now. {@code viaLink} is true only for a verified join link. */
    private Eligibility eligibility(EventAccess.Context context, EventParticipant existing, boolean viaLink, Instant now) {
        Event event = context.event();
        boolean spots = hasSpot(event);
        String reason = null;
        boolean linkRequired = false;
        ParticipantStatus current = existing == null ? null : existing.getStatus();

        if (current == ParticipantStatus.APPROVED) {
            reason = "You are already taking part";
        } else if (current == ParticipantStatus.PENDING_APPROVAL) {
            reason = "Your registration is waiting for an organizer's approval";
        } else if (current == ParticipantStatus.REJECTED) {
            reason = "An organizer declined your registration. Contact them if you think this is a mistake";
        } else if (current == ParticipantStatus.REMOVED) {
            reason = "An organizer removed you from this event. Only they can add you again";
        } else if (!context.organizationActive()) {
            reason = "This organization is read-only at the moment";
        } else if (!registrationOpen(event, now)) {
            reason = switch (event.getStatus()) {
                case DRAFT, UPCOMING -> "Registration has not opened yet";
                case CANCELLED -> "This event was cancelled";
                case COMPLETED -> "This event has finished";
                default -> "Registration is closed";
            };
        } else if (!spots) {
            reason = "The event is full";
        } else if (!viaLink && !event.isAllowSelfRegistration()) {
            reason = "Registration is by invitation only. Ask an organizer for the join link";
            linkRequired = true;
        }
        return new Eligibility(reason == null, reason, event.isRequireOrganizerApproval(), linkRequired, spots);
    }

    /** Open, or closed with late registration allowed and matching not yet due. Times are checked in case the scheduler lags. */
    private static boolean registrationOpen(Event event, Instant now) {
        boolean beforeClose = event.getRegistrationClosesAt() == null || now.isBefore(event.getRegistrationClosesAt());
        boolean beforeMatching = event.getMatchingScheduledAt() == null || now.isBefore(event.getMatchingScheduledAt());
        return switch (event.getStatus()) {
            case REGISTRATION_OPEN -> beforeClose || (event.isAllowLateRegistration() && beforeMatching);
            case REGISTRATION_CLOSED -> event.isAllowLateRegistration() && beforeMatching;
            default -> false;
        };
    }

    private static String leaveBlockedReason(Event event, EventParticipant participant) {
        if (event.getStatus().isTerminal()) {
            return "This event has ended";
        }
        if (event.getStatus().isMatchingOrLater()) {
            return "Matching has started, so you can no longer leave. Contact an organizer";
        }
        if (participant.getStatus() == ParticipantStatus.APPROVED && !event.isAllowMemberWithdrawal()) {
            return "This event does not allow participants to withdraw. Contact an organizer";
        }
        return null;
    }

    private boolean hasSpot(Event event) {
        Integer limit = event.getParticipantLimit();
        return limit == null || participants.countByEventIdAndStatusIn(event.getId(), HOLDING) < limit;
    }

    private Event lockForOrganizer(UUID eventId, UUID organizerId) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, organizerId);
        if (!context.organizationActive()) {
            throw new BusinessRuleException("This organization is read-only at the moment");
        }
        return event;
    }

    private static void requireBeforeMatching(Event event) {
        if (!PUBLISHED_BEFORE_MATCHING.contains(event.getStatus())) {
            throw new BusinessRuleException(event.getStatus() == EventStatus.DRAFT
                    ? "Publish the event before managing participants"
                    : "Participants can no longer change at this stage of the event");
        }
    }

    private EventParticipant find(UUID eventId, UUID participantId) {
        return participants.findByIdAndEventId(participantId, eventId).orElseThrow(() -> new ResourceNotFoundException("Participant"));
    }

    private Map<ParticipantStatus, Long> counts(UUID eventId) {
        Map<ParticipantStatus, Long> counts = new EnumMap<>(ParticipantStatus.class);
        for (ParticipantStatus status : ParticipantStatus.values()) {
            counts.put(status, 0L);
        }
        for (Object[] row : participants.countByStatus(eventId)) {
            counts.put((ParticipantStatus) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static boolean linkMatches(Event event, String token) {
        String stored = event.getJoinLinkTokenHash();
        return stored != null
                && MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), TokenGenerator.hash(token.trim()).getBytes(StandardCharsets.UTF_8));
    }

    private void record(EventParticipant participant, ParticipantAction.Type type, UUID actor, String reason, Instant now) {
        actions.save(new ParticipantAction(participant.getEventId(), participant.getId(), type, actor, reason, now));
        Notifier.ParticipantChange change = switch (type) {
            case JOINED -> Notifier.ParticipantChange.JOINED;
            case REQUESTED -> Notifier.ParticipantChange.REQUESTED;
            case ADDED -> Notifier.ParticipantChange.ADDED;
            case APPROVED -> Notifier.ParticipantChange.APPROVED;
            case REJECTED -> Notifier.ParticipantChange.REJECTED;
            case REMOVED -> Notifier.ParticipantChange.REMOVED;
            default -> null; // WITHDREW, ONBOARDED: the user did it themselves
        };
        if (change != null) {
            notifier.participantChanged(participant.getEventId(), participant.getUserId(), change, reason);
        }
    }

    private ParticipantView view(EventParticipant participant) {
        String name = users.findById(participant.getUserId()).map(ParticipantService::nameOf).orElse("A member");
        return view(participant, name);
    }

    private static ParticipantView view(EventParticipant p, String name) {
        return new ParticipantView(
                p.getId(), p.getUserId(), name, p.getStatus(), p.getSource(), p.getRegisteredAt(), p.getApprovedAt(),
                p.getRejectedAt(), p.getWithdrawnAt(), p.getRemovedAt(), p.getDecisionReason(), p.getOnboardingCompletedAt() != null);
    }

    static String nameOf(User user) {
        return user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getFullName();
    }

    private static Set<ParticipantStatus> parseStatus(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            return EnumSet.allOf(ParticipantStatus.class);
        }
        try {
            return EnumSet.of(ParticipantStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            throw new FieldValidationException("status", "is not a valid filter value");
        }
    }

    private static String likePattern(String search) {
        if (search == null || search.isBlank()) {
            return "";
        }
        return "%" + search.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

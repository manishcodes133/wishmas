package com.wishmas.events;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.api.ApiError.FieldViolation;
import com.wishmas.notifications.Notifier;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only code that changes an event's status (apart from the scheduler's guarded SQL, which applies
 * the same two scheduled moves). Every change is checked against {@link #ALLOWED} and recorded in
 * {@code event_status_changes}.
 *
 * <p>MATCHING and ACTIVE are driven by the matching module, REVEAL_PENDING and COMPLETED by the
 * reveal module, both through {@link #transition}.
 */
@Service
public class EventLifecycle {

    static final Map<EventStatus, Set<EventStatus>> ALLOWED = new EnumMap<>(EventStatus.class);

    static {
        ALLOWED.put(EventStatus.DRAFT, EnumSet.of(EventStatus.UPCOMING, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.UPCOMING, EnumSet.of(EventStatus.REGISTRATION_OPEN, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.REGISTRATION_OPEN, EnumSet.of(EventStatus.REGISTRATION_CLOSED, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.REGISTRATION_CLOSED, EnumSet.of(EventStatus.MATCHING, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.MATCHING, EnumSet.of(EventStatus.ACTIVE, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.ACTIVE, EnumSet.of(EventStatus.REVEAL_PENDING, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.REVEAL_PENDING, EnumSet.of(EventStatus.COMPLETED, EventStatus.CANCELLED));
        ALLOWED.put(EventStatus.COMPLETED, EnumSet.noneOf(EventStatus.class));
        ALLOWED.put(EventStatus.CANCELLED, EnumSet.noneOf(EventStatus.class));
    }

    private final EventRepository events;
    private final EventStatusChangeRepository history;
    private final EventAccess access;
    private final Clock clock;
    private final Notifier notifier;
    private final AuditLog audit;

    EventLifecycle(EventRepository events, EventStatusChangeRepository history, EventAccess access, Clock clock, Notifier notifier, AuditLog audit) {
        this.audit = audit;
        this.events = events;
        this.history = history;
        this.access = access;
        this.clock = clock;
        this.notifier = notifier;
    }

    static boolean isAllowed(EventStatus from, EventStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    /** DRAFT → UPCOMING (and straight on to REGISTRATION_OPEN if its opening time has already passed). */
    @Transactional
    public void publish(UUID eventId, UUID actorId) {
        Event event = lockForOrganizer(eventId, actorId);
        publish(event, actorId);
    }

    /** Used by {@link #publish(UUID, UUID)} and by "create and publish" inside the creating transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    void publish(Event event, UUID actorId) {
        Instant now = Instant.now(clock);
        requireState(event, EventStatus.DRAFT, "publish");
        List<FieldViolation> issues = EventRules.publishIssues(event, now);
        if (!issues.isEmpty()) {
            throw new FieldValidationException(issues);
        }
        event.markPublished(now);
        move(event, EventStatus.UPCOMING, actorId, "Published", false, now);
        if (!event.getRegistrationOpensAt().isAfter(now)) {
            move(event, EventStatus.REGISTRATION_OPEN, null, "Registration opening time had already passed when the event was published", false, now);
        }
    }

    /**
     * UPCOMING → REGISTRATION_OPEN. Before the scheduled opening time this needs an explicit
     * {@code override}, which is recorded in the history.
     */
    @Transactional
    public void openRegistration(UUID eventId, UUID actorId, boolean override) {
        Event event = lockForOrganizer(eventId, actorId);
        Instant now = Instant.now(clock);
        requireState(event, EventStatus.UPCOMING, "open registration for");
        if (event.getRegistrationClosesAt() == null || !event.getRegistrationClosesAt().isAfter(now)) {
            throw new BusinessRuleException("The registration closing time has passed. Move it to the future in settings first.");
        }
        boolean early = event.getRegistrationOpensAt() != null && event.getRegistrationOpensAt().isAfter(now);
        if (early && !override) {
            throw new BusinessRuleException("Registration is scheduled to open on " + format(event.getRegistrationOpensAt(), event.getTimeZone())
                    + ". Confirm that you want to open it early.");
        }
        move(event, EventStatus.REGISTRATION_OPEN, actorId, early ? "Opened early by an organizer" : "Opened by an organizer", early, now);
    }

    /** REGISTRATION_OPEN → REGISTRATION_CLOSED: no new registrations after this. */
    @Transactional
    public void closeRegistration(UUID eventId, UUID actorId) {
        Event event = lockForOrganizer(eventId, actorId);
        Instant now = Instant.now(clock);
        requireState(event, EventStatus.REGISTRATION_OPEN, "close registration for");
        // The minimum number of participants is enforced when matching runs, not here.
        boolean early = event.getRegistrationClosesAt() != null && event.getRegistrationClosesAt().isAfter(now);
        move(event, EventStatus.REGISTRATION_CLOSED, actorId, early ? "Closed early by an organizer" : "Closed by an organizer", false, now);
    }

    /** Any non-final state → CANCELLED, with a reason. The event and its history are kept. */
    @Transactional
    public void cancel(UUID eventId, UUID actorId, String reason) {
        Event event = lockForOrganizer(eventId, actorId);
        Instant now = Instant.now(clock);
        if (event.getStatus().isTerminal()) {
            throw new ConflictException("A " + event.getStatus().label() + " event cannot be cancelled");
        }
        String trimmed = reason.trim();
        event.markCancelled(actorId, trimmed, now);
        move(event, EventStatus.CANCELLED, actorId, trimmed, false, now);
        audit.of(AuditAction.EVENT_CANCELLED, actorId).target("EVENT", eventId).organization(event.getOrganizationId()).event(eventId)
                .detail("reason", trimmed).record();
    }

    /**
     * Platform administration: cancels any non-final event regardless of organization roles. The
     * caller ({@code admin} module) has already checked the platform role and records its own audit.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelByPlatform(Event event, UUID adminId, String reason) {
        if (event.getStatus().isTerminal()) {
            throw new ConflictException("A " + event.getStatus().label() + " event cannot be cancelled");
        }
        Instant now = Instant.now(clock);
        String trimmed = reason.trim();
        event.markCancelled(adminId, trimmed, now);
        move(event, EventStatus.CANCELLED, adminId, "Cancelled by Wishmas: " + trimmed, false, now);
    }

    /**
     * For other modules (matching, reveal) that drive the later stages inside their own transaction,
     * after locking the event row with {@link EventRepository#lockById}. Still validated against the
     * transition table and recorded in the history.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void transition(Event event, EventStatus to, UUID actorId, String reason) {
        move(event, to, actorId, reason, false, Instant.now(clock));
    }

    /** Validates and applies one move, and records it. */
    void move(Event event, EventStatus to, UUID actorId, String reason, boolean override, Instant now) {
        EventStatus from = event.getStatus();
        if (!isAllowed(from, to)) {
            throw new ConflictException("An event cannot go from " + from.label() + " to " + to.label());
        }
        event.setStatus(to);
        events.saveAndFlush(event);
        history.save(new EventStatusChange(event.getId(), from, to, actorId, reason, override, now));
        if (to == EventStatus.CANCELLED) {
            notifier.eventCancelled(event.getId(), reason);
        }
        // COMPLETED is reached only through the reveal (Phase 15), which sends the FINAL_REVEAL
        // notification itself, so participants are not told twice.
    }

    /** Records the creation of an event (no previous status). */
    void recordCreated(Event event, UUID actorId, Instant now) {
        history.save(new EventStatusChange(event.getId(), null, EventStatus.DRAFT, actorId, "Created", false, now));
    }

    private Event lockForOrganizer(UUID eventId, UUID actorId) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, actorId);
        if (!context.organizationActive()) {
            throw new BusinessRuleException("This organization is " + context.organization().getStatus().name().toLowerCase() + " and is read-only");
        }
        return event;
    }

    private static void requireState(Event event, EventStatus expected, String action) {
        if (event.getStatus() != expected) {
            throw new ConflictException("You can only " + action + " an event that is " + expected.label() + " (this one is " + event.getStatus().label() + ")");
        }
    }

    static String format(Instant instant, String zone) {
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(Locale.ENGLISH)
                .withZone(ZoneId.of(zone))
                .format(instant) + " (" + zone + ")";
    }
}

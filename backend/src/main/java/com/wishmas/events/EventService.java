package com.wishmas.events;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.common.api.ApiError.FieldViolation;
import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.organizations.Organization;
import com.wishmas.organizations.OrganizationAccess;
import com.wishmas.organizations.Slugs;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creating, reading, configuring and summarizing events. Status changes are delegated to
 * {@link EventLifecycle}; this class never sets a status itself.
 */
@Service
public class EventService {

    private static final Set<String> STATUS_FILTERS =
            java.util.Arrays.stream(EventStatus.values()).map(Enum::name).collect(Collectors.toCollection(HashSet::new));
    private static final Set<String> TYPE_FILTERS =
            java.util.Arrays.stream(EventType.values()).map(Enum::name).collect(Collectors.toCollection(HashSet::new));
    private static final Map<String, String> SORTS = Map.of(
            "created", "createdAt",
            "name", "name",
            "giftExchange", "giftExchangeAt",
            "registrationOpens", "registrationOpensAt");

    static {
        STATUS_FILTERS.add("ALL");
        TYPE_FILTERS.add("ALL");
    }

    private final EventRepository events;
    private final EventStatusChangeRepository history;
    private final EventAccess access;
    private final EventLifecycle lifecycle;
    private final OrganizationAccess organizationAccess;
    private final UserRepository users;
    private final Clock clock;
    private final JdbcTemplate jdbc;

    private final AuditLog audit;

    EventService(
            EventRepository events,
            EventStatusChangeRepository history,
            EventAccess access,
            EventLifecycle lifecycle,
            OrganizationAccess organizationAccess,
            UserRepository users,
            Clock clock,
            JdbcTemplate jdbc,
            AuditLog audit) {
        this.audit = audit;
        this.events = events;
        this.history = history;
        this.access = access;
        this.lifecycle = lifecycle;
        this.organizationAccess = organizationAccess;
        this.users = users;
        this.clock = clock;
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ create

    @Transactional
    public EventResponse create(UUID organizationId, UUID actorId, EventRequest request) {
        OrganizationAccess.Context org = organizationAccess.withRole(organizationId, actorId, MembershipRole.ADMIN);
        organizationAccess.requireWritable(org.organization());

        List<FieldViolation> errors = new ArrayList<>();
        EventRules.Times times = EventRules.resolve(request, errors);
        EventRules.validate(request, times, errors);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        String slug = Slugs.unique(request.name().trim(), "event", candidate -> events.existsByOrganizationIdAndSlug(organizationId, candidate));
        Event event = new Event(organizationId, actorId, slug);
        apply(event, request, times);
        events.saveAndFlush(event);
        lifecycle.recordCreated(event, actorId, Instant.now(clock));
        audit.of(AuditAction.EVENT_CREATED, actorId).target("EVENT", event.getId()).organization(organizationId).event(event.getId())
                .detail("type", event.getType()).record();

        if (EventRequest.flag(request.publish(), false)) {
            // Same transaction: if the event is not ready, nothing is saved and the errors come back.
            lifecycle.publish(event, actorId);
        }
        return toResponse(new EventAccess.Context(event, org.organization(), org.role()));
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public PageResponse<EventSummary> list(
            UUID organizationId, UUID actorId, String status, String type, String search, String sort, String order, int page, int size) {
        OrganizationAccess.Context org = organizationAccess.member(organizationId, actorId);
        boolean organizer = org.role().atLeast(MembershipRole.ADMIN);
        String statusFilter = filter("status", status, STATUS_FILTERS);
        String typeFilter = filter("type", type, TYPE_FILTERS);
        if ("DRAFT".equals(statusFilter) && !organizer) {
            statusFilter = "__NONE__"; // members never see drafts; an explicit filter just yields nothing
        }
        String property = SORTS.getOrDefault(sort == null ? "created" : sort, "createdAt");
        Sort.Direction direction = "asc".equalsIgnoreCase(order) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(direction, property).and(Sort.by(Sort.Direction.DESC, "id")));
        org.springframework.data.domain.Page<Event> found = events.search(organizationId, organizer, statusFilter, typeFilter, likePattern(search), pageable);
        Map<UUID, Integer> counts = approvedCounts(found.getContent().stream().map(Event::getId).toList());
        return PageResponse.from(found, e -> toSummary(e, counts.getOrDefault(e.getId(), 0)));
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID eventId, UUID actorId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        return toResponse(access.view(event, actorId));
    }

    // ------------------------------------------------------------------ update

    /**
     * Replaces the editable configuration. What may change depends on the status: after publishing the
     * type is fixed; once registration is open its opening time and the time zone are fixed; from
     * matching on only the descriptive texts can change; completed and cancelled events are frozen.
     * A locked field sent with a different value is rejected (not silently ignored).
     */
    @Transactional
    public EventResponse update(UUID eventId, UUID actorId, EventRequest request) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, actorId);
        organizationAccess.requireWritable(context.organization());
        EventStatus status = event.getStatus();
        if (status.isTerminal()) {
            throw new BusinessRuleException("A " + status.label() + " event can no longer be changed");
        }

        List<FieldViolation> errors = new ArrayList<>();
        EventRules.Times times = EventRules.resolve(request, errors);
        EventRules.validate(request, times, errors);
        rejectLockedChanges(event, request, times, errors);

        Instant now = Instant.now(clock);
        if (status == EventStatus.UPCOMING && changed(event.getRegistrationOpensAt(), times.opensAt())
                && times.opensAt() != null && !times.opensAt().isAfter(now)) {
            errors.add(new FieldViolation("registrationOpensAt", "Must be in the future. To open registration now, use \"Open registration\""));
        }
        if (status.isPublished() && changed(event.getRegistrationClosesAt(), times.closesAt())
                && (times.closesAt() == null || !times.closesAt().isAfter(now)) && status.compareTo(EventStatus.REGISTRATION_CLOSED) < 0) {
            errors.add(new FieldViolation("registrationClosesAt", "Must be in the future. To close registration now, use \"Close registration\""));
        }
        if (status.isPublished()) {
            for (FieldViolation issue : EventRules.publishIssues(eventAfter(request, times, event), now)) {
                boolean editedNow = switch (issue.field()) {
                    case "registrationOpensAt" -> changed(event.getRegistrationOpensAt(), times.opensAt());
                    case "registrationClosesAt" -> changed(event.getRegistrationClosesAt(), times.closesAt());
                    case "giftExchangeAt" -> changed(event.getGiftExchangeAt(), times.exchangeAt());
                    default -> true;
                };
                if (editedNow && errors.stream().noneMatch(e -> e.field().equals(issue.field()))) {
                    errors.add(issue); // a published event cannot lose a required date
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        apply(event, request, times);
        events.saveAndFlush(event);
        return toResponse(context);
    }

    private void rejectLockedChanges(Event event, EventRequest r, EventRules.Times t, List<FieldViolation> errors) {
        EventStatus status = event.getStatus();
        if (status.isPublished() && r.eventType() != null && r.eventType() != event.getType()) {
            errors.add(new FieldViolation("eventType", "The event type cannot change after the event is published"));
        }
        if (status.compareTo(EventStatus.REGISTRATION_OPEN) >= 0) {
            if (changed(event.getRegistrationOpensAt(), t.opensAt())) {
                errors.add(new FieldViolation("registrationOpensAt", "Registration has already opened"));
            }
            if (!Objects.equals(event.getTimeZone(), r.timeZone())) {
                errors.add(new FieldViolation("timeZone", "The time zone cannot change once registration has opened"));
            }
        }
        if (status.isMatchingOrLater()) {
            String locked = "This setting is fixed once matching has started";
            boolean budget = event.isHasBudgetLimit() != EventRequest.flag(r.hasBudgetLimit(), false)
                    || (event.isHasBudgetLimit() && (changed(event.getMinimumBudget(), r.minimumBudget())
                            || changed(event.getMaximumBudget(), r.maximumBudget()) || !Objects.equals(event.getCurrency(), r.currency())));
            if (budget) errors.add(new FieldViolation("maximumBudget", locked));
            if (changed(event.getRegistrationClosesAt(), t.closesAt())) errors.add(new FieldViolation("registrationClosesAt", locked));
            if (!Objects.equals(event.getParticipantLimit(), r.participantLimit())) errors.add(new FieldViolation("participantLimit", locked));
            if (event.getMinimumParticipants() != (r.minimumParticipants() == null ? 3 : r.minimumParticipants())) {
                errors.add(new FieldViolation("minimumParticipants", locked));
            }
            if (changed(event.getMatchingScheduledAt(), t.matchingAt())) errors.add(new FieldViolation("matchingScheduledAt", locked));
            if (changed(event.getGiftPurchaseDeadline(), t.purchaseDeadline())) errors.add(new FieldViolation("giftPurchaseDeadline", locked));
            if (changed(event.getGiftExchangeAt(), t.exchangeAt())) errors.add(new FieldViolation("giftExchangeAt", locked));
            if (changed(event.getRevealScheduledAt(), t.revealAt())) errors.add(new FieldViolation("revealScheduledAt", locked));
            if (event.isRequireWishlist() != EventRequest.flag(r.requireWishlist(), event.isRequireWishlist())
                    || event.isAllowAnonymousChat() != EventRequest.flag(r.allowAnonymousChat(), event.isAllowAnonymousChat())
                    || event.isAllowWishlistUpdatesAfterMatching() != EventRequest.flag(r.allowWishlistUpdatesAfterMatching(), event.isAllowWishlistUpdatesAfterMatching())
                    || event.isAllowSelfRegistration() != EventRequest.flag(r.allowSelfRegistration(), event.isAllowSelfRegistration())
                    || event.isRequireOrganizerApproval() != EventRequest.flag(r.requireOrganizerApproval(), event.isRequireOrganizerApproval())
                    || event.isAllowLateRegistration() != EventRequest.flag(r.allowLateRegistration(), event.isAllowLateRegistration())
                    || event.isAllowMemberWithdrawal() != EventRequest.flag(r.allowMemberWithdrawal(), event.isAllowMemberWithdrawal())) {
                errors.add(new FieldViolation("participation", locked));
            }
        }
    }

    /** A throwaway copy with the requested dates, to run the publish checks against the edited values. */
    private static Event eventAfter(EventRequest r, EventRules.Times t, Event current) {
        Event copy = new Event(current.getOrganizationId(), current.getCreatedByUserId(), current.getSlug());
        copy.applyRegistration(t.opensAt(), t.closesAt(), null, 3, true, false, false, true);
        copy.applySchedule(r.timeZone(), t.matchingAt(), t.purchaseDeadline(), t.exchangeAt(), t.revealAt());
        return copy;
    }

    private static void apply(Event event, EventRequest r, EventRules.Times t) {
        event.applyBasics(r.name().trim(), blankToNull(r.description()), r.eventType(), blankToNull(r.coverImageUrl()), blankToNull(r.customMessage()));
        event.applyBudget(EventRequest.flag(r.hasBudgetLimit(), false), r.minimumBudget(), r.maximumBudget(), blankToNull(r.currency()));
        event.applyRegistration(
                t.opensAt(),
                t.closesAt(),
                r.participantLimit(),
                r.minimumParticipants() == null ? 3 : r.minimumParticipants(),
                EventRequest.flag(r.allowSelfRegistration(), true),
                EventRequest.flag(r.requireOrganizerApproval(), false),
                EventRequest.flag(r.allowLateRegistration(), false),
                EventRequest.flag(r.allowMemberWithdrawal(), true));
        event.applySchedule(r.timeZone(), t.matchingAt(), t.purchaseDeadline(), t.exchangeAt(), t.revealAt());
        event.applyParticipation(
                EventRequest.flag(r.requireWishlist(), false),
                EventRequest.flag(r.allowAnonymousChat(), true),
                EventRequest.flag(r.allowWishlistUpdatesAfterMatching(), true));
        event.applyWall(EventRequest.flag(r.wallEnabled(), event.isWallEnabled()), EventRequest.flag(r.allowAnonymousWallPosts(), event.isAllowAnonymousWallPosts()));
    }

    // ------------------------------------------------------------------ dashboard

    @Transactional(readOnly = true)
    public EventDashboard dashboard(UUID eventId, UUID actorId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, actorId);
        Instant now = Instant.now(clock);
        EventStatus status = event.getStatus();

        List<EventDashboard.Milestone> milestones = new ArrayList<>();
        milestone(milestones, "registrationOpens", "Registration opens", event.getRegistrationOpensAt(), now);
        milestone(milestones, "registrationCloses", "Registration closes", event.getRegistrationClosesAt(), now);
        milestone(milestones, "matching", "Secret Santa matching", event.getMatchingScheduledAt(), now);
        milestone(milestones, "giftPurchaseDeadline", "Buy gifts by", event.getGiftPurchaseDeadline(), now);
        milestone(milestones, "giftExchange", "Gift exchange", event.getGiftExchangeAt(), now);
        milestone(milestones, "reveal", "Reveal", event.getRevealScheduledAt(), now);

        List<String> attention = new ArrayList<>();
        if (!status.isTerminal()) {
            if (status == EventStatus.UPCOMING && within(event.getRegistrationOpensAt(), now, Duration.ofDays(3))) attention.add("REGISTRATION_OPENS_SOON");
            if (status == EventStatus.REGISTRATION_OPEN && within(event.getRegistrationClosesAt(), now, Duration.ofDays(3))) attention.add("REGISTRATION_CLOSES_SOON");
            if (!status.isMatchingOrLater() && event.getMatchingScheduledAt() != null) {
                if (!event.getMatchingScheduledAt().isAfter(now)) attention.add("MATCHING_DATE_PASSED");
                else if (within(event.getMatchingScheduledAt(), now, Duration.ofDays(7))) attention.add("MATCHING_SOON");
            }
            if (within(event.getGiftPurchaseDeadline(), now, Duration.ofDays(3))) attention.add("GIFT_DEADLINE_SOON");
            if (within(event.getGiftExchangeAt(), now, Duration.ofDays(7))) attention.add("GIFT_EXCHANGE_SOON");
            if (within(event.getRevealScheduledAt(), now, Duration.ofDays(3))) attention.add("REVEAL_SOON");
        }

        EventDashboard.RegistrationPhase phase;
        if (event.getRegistrationOpensAt() == null || status == EventStatus.DRAFT) {
            phase = event.getRegistrationOpensAt() == null ? EventDashboard.RegistrationPhase.NOT_SCHEDULED : EventDashboard.RegistrationPhase.NOT_YET_OPEN;
        } else if (status == EventStatus.UPCOMING) {
            phase = EventDashboard.RegistrationPhase.NOT_YET_OPEN;
        } else if (status == EventStatus.REGISTRATION_OPEN) {
            phase = EventDashboard.RegistrationPhase.OPEN;
        } else {
            phase = EventDashboard.RegistrationPhase.CLOSED;
        }

        List<FieldViolation> publishIssues = context.isOrganizer() && status == EventStatus.DRAFT ? EventRules.publishIssues(event, now) : List.of();
        List<EventDashboard.StatusChangeView> changes = context.isOrganizer() ? historyOf(event) : List.of();
        int step = status == EventStatus.CANCELLED ? -1 : EventStatus.PATH.indexOf(status);
        return new EventDashboard(toResponse(context), step, EventStatus.PATH.size(), phase, milestones, attention, publishIssues, changes);
    }

    private List<EventDashboard.StatusChangeView> historyOf(Event event) {
        List<EventStatusChange> rows = history.findTop20ByEventIdOrderByOccurredAtDesc(event.getId());
        Map<UUID, String> names = namesOf(rows.stream().map(EventStatusChange::getActorUserId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return rows.stream()
                .map(c -> new EventDashboard.StatusChangeView(
                        c.getFromStatus(), c.getToStatus(), c.getActorUserId() == null ? "Automatic" : names.getOrDefault(c.getActorUserId(), "An organizer"),
                        c.getReason(), c.isOverrideUsed(), c.getOccurredAt()))
                .toList();
    }

    private static void milestone(List<EventDashboard.Milestone> list, String key, String label, Instant at, Instant now) {
        if (at != null) {
            list.add(new EventDashboard.Milestone(key, label, at, !at.isAfter(now)));
        }
    }

    private static boolean within(Instant at, Instant now, Duration window) {
        return at != null && at.isAfter(now) && !at.isAfter(now.plus(window));
    }

    // ------------------------------------------------------------------ mapping

    EventResponse toResponse(EventAccess.Context context) {
        Event e = context.event();
        Organization org = context.organization();
        String zone = e.getTimeZone();
        String creator = namesOf(Set.of(e.getCreatedByUserId())).getOrDefault(e.getCreatedByUserId(), "An organizer");
        return new EventResponse(
                e.getId(),
                org.getId(),
                org.getName(),
                e.getName(),
                e.getSlug(),
                e.getDescription(),
                e.getType(),
                e.getCoverImageUrl(),
                e.getCustomMessage(),
                zone,
                e.getStatus(),
                new EventResponse.Budget(e.isHasBudgetLimit(), e.getMinimumBudget(), e.getMaximumBudget(), e.getCurrency()),
                new EventResponse.Registration(
                        e.getRegistrationOpensAt(), e.getRegistrationClosesAt(), e.getParticipantLimit(), e.getMinimumParticipants(),
                        e.isAllowSelfRegistration(), e.isRequireOrganizerApproval(), e.isAllowLateRegistration(), e.isAllowMemberWithdrawal()),
                new EventResponse.Schedule(e.getMatchingScheduledAt(), e.getGiftPurchaseDeadline(), e.getGiftExchangeAt(), e.getRevealScheduledAt()),
                new EventResponse.LocalSchedule(
                        EventRules.toLocal(e.getRegistrationOpensAt(), zone),
                        EventRules.toLocal(e.getRegistrationClosesAt(), zone),
                        EventRules.toLocal(e.getMatchingScheduledAt(), zone),
                        EventRules.toLocal(e.getGiftPurchaseDeadline(), zone),
                        EventRules.toLocal(e.getGiftExchangeAt(), zone),
                        EventRules.toLocal(e.getRevealScheduledAt(), zone)),
                new EventResponse.Participation(e.isRequireWishlist(), e.isAllowAnonymousChat(), e.isAllowWishlistUpdatesAfterMatching(),
                        e.isWallEnabled(), e.isAllowAnonymousWallPosts()),
                approvedCounts(List.of(e.getId())).getOrDefault(e.getId(), 0),
                creator,
                e.getPublishedAt(),
                e.getCancelledAt(),
                e.getCancellationReason(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                access.permissionsFor(context));
    }

    private static EventSummary toSummary(Event e, int approved) {
        return new EventSummary(
                e.getId(), e.getName(), e.getSlug(), e.getType(), e.getStatus(), e.getCoverImageUrl(), e.getTimeZone(),
                e.getRegistrationOpensAt(), e.getRegistrationClosesAt(), e.getGiftExchangeAt(), approved, e.getParticipantLimit(), e.getCreatedAt());
    }

    /** Confirmed participants per event. Read with SQL so this module does not depend on the participants module. */
    private Map<UUID, Integer> approvedCounts(List<UUID> eventIds) {
        if (eventIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> counts = new java.util.HashMap<>();
        jdbc.query(
                "select event_id, count(*) from event_participants where status = 'APPROVED' and event_id = any(?) group by event_id",
                rs -> {
                    counts.put(rs.getObject(1, UUID.class), rs.getInt(2));
                },
                (Object) eventIds.toArray(UUID[]::new));
        return counts;
    }

    private Map<UUID, String> namesOf(Set<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, EventService::displayName, (a, b) -> a));
    }

    private static String displayName(User user) {
        String name = user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getFullName();
        return name == null || name.isBlank() ? "An organizer" : name;
    }

    // ------------------------------------------------------------------ helpers

    private static String filter(String field, String value, Set<String> allowed) {
        String normalized = value == null || value.isBlank() ? "ALL" : value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw new FieldValidationException(field, "is not a valid filter value");
        }
        return normalized;
    }

    private static String likePattern(String search) {
        if (search == null || search.isBlank()) {
            return "";
        }
        return "%" + search.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static boolean changed(Instant current, Instant requested) {
        return !Objects.equals(current, requested);
    }

    private static boolean changed(BigDecimal current, BigDecimal requested) {
        if (current == null || requested == null) {
            return current != requested;
        }
        return current.compareTo(requested) != 0;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

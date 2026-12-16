package com.wishmas.matching;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventLifecycle;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.matching.MatchingDtos.AuditEntry;
import com.wishmas.matching.MatchingDtos.Configuration;
import com.wishmas.matching.MatchingDtos.ConfigurationRequest;
import com.wishmas.matching.MatchingDtos.ExclusionRequest;
import com.wishmas.matching.MatchingDtos.ExclusionView;
import com.wishmas.matching.MatchingDtos.ExecuteRequest;
import com.wishmas.matching.MatchingDtos.Issue;
import com.wishmas.matching.MatchingDtos.Readiness;
import com.wishmas.matching.MatchingDtos.Status;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import com.wishmas.notifications.Notifier;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Organizer side of matching: configuration, exclusions, readiness and execution. It never returns
 * or logs assignment pairs; participants read their own assignment through {@link AssignmentService}.
 *
 * <p>Execution locks the event row, so two organizers cannot run matching at once; a unique index
 * allows one active run per event. Running it again without {@code rematch} returns the existing
 * result (idempotent). A rematch is owner-only, needs a reason, keeps the old run (superseded) for
 * the audit trail and replaces every assignment at once — never silently.
 */
@Service
public class MatchingService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EventRepository events;
    private final EventAccess access;
    private final EventLifecycle lifecycle;
    private final MatchingStore store;
    private final MembershipRepository memberships;
    private final UserRepository users;
    private final Clock clock;
    private final Notifier notifier;

    private final AuditLog audit;

    MatchingService(
            EventRepository events,
            EventAccess access,
            EventLifecycle lifecycle,
            MatchingStore store,
            MembershipRepository memberships,
            UserRepository users,
            Clock clock,
            Notifier notifier,
            AuditLog audit) {
        this.audit = audit;
        this.events = events;
        this.access = access;
        this.lifecycle = lifecycle;
        this.store = store;
        this.memberships = memberships;
        this.users = users;
        this.clock = clock;
        this.notifier = notifier;
    }

    // ------------------------------------------------------------------ configuration

    @Transactional(readOnly = true)
    public Configuration configuration(UUID eventId, UUID organizerId) {
        Event event = organizerEvent(eventId, organizerId);
        return configurationView(event);
    }

    @Transactional
    public Configuration updateConfiguration(UUID eventId, UUID organizerId, ConfigurationRequest request) {
        Event event = lockedForChanges(eventId, organizerId);
        store.saveConfiguration(eventId, request.preventReciprocalPairs(), request.useHistoricalExclusions(), organizerId);
        store.audit(eventId, null, "CONFIGURATION_UPDATED", organizerId,
                "Reciprocal pairs " + (request.preventReciprocalPairs() ? "prevented" : "allowed")
                        + "; previous pairs " + (request.useHistoricalExclusions() ? "avoided" : "allowed"));
        return configurationView(event);
    }

    @Transactional
    public Configuration addExclusion(UUID eventId, UUID organizerId, ExclusionRequest request) {
        Event event = lockedForChanges(eventId, organizerId);
        if (request.giverUserId().equals(request.receiverUserId())) {
            throw new FieldValidationException("receiverUserId", "Choose two different people");
        }
        for (UUID user : List.of(request.giverUserId(), request.receiverUserId())) {
            memberships.findByOrganizationIdAndUserId(event.getOrganizationId(), user)
                    .filter(m -> m.isActive())
                    .orElseThrow(() -> new FieldValidationException(user.equals(request.giverUserId()) ? "giverUserId" : "receiverUserId",
                            "Only members of this organization can be excluded"));
        }
        if (store.exclusionExists(eventId, request.giverUserId(), request.receiverUserId())) {
            throw new ConflictException("This exclusion already exists");
        }
        boolean mutual = request.mutual() == null || request.mutual();
        store.addExclusion(eventId, request.giverUserId(), request.receiverUserId(), mutual, blankToNull(request.reason()), organizerId);
        store.audit(eventId, null, "EXCLUSION_ADDED", organizerId, mutual ? "Mutual exclusion added" : "One-way exclusion added");
        return configurationView(event);
    }

    @Transactional
    public Configuration removeExclusion(UUID eventId, UUID exclusionId, UUID organizerId) {
        Event event = lockedForChanges(eventId, organizerId);
        if (!store.deleteExclusion(eventId, exclusionId)) {
            throw new ResourceNotFoundException("Exclusion");
        }
        store.audit(eventId, null, "EXCLUSION_REMOVED", organizerId, "Exclusion removed");
        return configurationView(event);
    }

    // ------------------------------------------------------------------ readiness, status, execution

    /** Readiness plus a dry run of the engine (the result is discarded, nothing is stored). */
    @Transactional
    public Readiness validate(UUID eventId, UUID organizerId) {
        Event event = organizerEvent(eventId, organizerId);
        Readiness readiness = readiness(event, true);
        store.audit(eventId, null, "VALIDATED", organizerId, readiness.ready() ? "Ready" : "Not ready");
        return readiness;
    }

    @Transactional(readOnly = true)
    public Status status(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        Optional<MatchingStore.Run> run = store.activeRun(eventId);
        if (!context.isOrganizer()) {
            return new Status(event.getStatus(), run.isPresent(), run.map(MatchingStore.Run::executedAt).orElse(null),
                    null, null, false, false, null, List.of());
        }
        boolean owner = context.role() == MembershipRole.OWNER;
        Map<UUID, String> names = new HashMap<>();
        List<MatchingStore.AuditRow> rows = store.auditLog(eventId);
        names.putAll(namesOf(rows.stream().map(MatchingStore.AuditRow::actorUserId).filter(java.util.Objects::nonNull).collect(Collectors.toSet())));
        List<AuditEntry> audit = rows.stream()
                .map(r -> new AuditEntry(r.action(), r.actorUserId() == null ? "Automatic" : names.getOrDefault(r.actorUserId(), "An organizer"),
                        r.details(), r.runNumber(), r.occurredAt()))
                .toList();
        boolean writable = context.organizationActive();
        return new Status(
                event.getStatus(),
                run.isPresent(),
                run.map(MatchingStore.Run::executedAt).orElse(null),
                run.map(MatchingStore.Run::participantCount).orElse(null),
                run.map(MatchingStore.Run::runNumber).orElse(null),
                writable && run.isEmpty() && event.getStatus() == EventStatus.REGISTRATION_CLOSED,
                writable && owner && run.isPresent() && event.getStatus() == EventStatus.ACTIVE,
                readiness(event, false),
                audit);
    }

    @Transactional(noRollbackFor = MatchingFailedException.class)
    public Status execute(UUID eventId, UUID organizerId, ExecuteRequest request) {
        if (!request.confirm()) {
            throw new FieldValidationException("confirm", "Confirm that you want to run the matching");
        }
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, organizerId);
        if (!context.organizationActive()) {
            throw new BusinessRuleException("This organization is read-only at the moment");
        }
        Optional<MatchingStore.Run> active = store.activeRun(eventId);
        Instant now = Instant.now(clock);

        if (!request.rematch()) {
            if (active.isPresent()) {
                return status(eventId, organizerId); // idempotent: matching already happened
            }
            if (event.getStatus() != EventStatus.REGISTRATION_CLOSED) {
                throw new ConflictException(event.getStatus() == EventStatus.REGISTRATION_OPEN
                        ? "Close registration before running the matching"
                        : "Matching can only run once registration is closed (this event is " + event.getStatus().label() + ")");
            }
        } else {
            if (context.role() != MembershipRole.OWNER) {
                throw new ApiException(ErrorCode.ACCESS_DENIED, "Only the organization's owner can redo the matching");
            }
            if (active.isEmpty() || event.getStatus() != EventStatus.ACTIVE) {
                throw new ConflictException("Rematching is only possible for an event that has been matched and is still active");
            }
            String reason = blankToNull(request.reason());
            if (reason == null || reason.length() < 5) {
                throw new FieldValidationException("reason", "Explain why the matching is being redone (at least 5 characters)");
            }
        }

        Readiness readiness = readiness(event, false);
        List<Issue> blocking = readiness.issues().stream()
                .filter(Issue::blocking)
                .filter(i -> !(request.rematch() && i.code().equals("STATUS")))
                .toList();
        if (!blocking.isEmpty()) {
            throw new BusinessRuleException(blocking.getFirst().message());
        }

        List<MatchingStore.Eligible> people = store.eligible(eventId);
        MatchingStore.Configuration config = store.configuration(eventId);
        BiPredicate<Integer, Integer> allowed = rules(eventId, people, config);
        MatchingEngine.Result result = MatchingEngine.solve(people.size(), allowed, config.preventReciprocalPairs(), RANDOM);
        if (result.outcome() != MatchingEngine.Outcome.FOUND || !MatchingEngine.isValid(result.receiverOf(), allowed, config.preventReciprocalPairs())) {
            String message = result.outcome() == MatchingEngine.Outcome.IMPOSSIBLE
                    ? "No valid assignment exists with the current participants and exclusions. Remove some exclusions and try again."
                    : "A valid assignment could not be found with the current rules. Remove some exclusions or allow reciprocal pairs.";
            store.audit(eventId, null, "EXECUTION_FAILED", organizerId,
                    people.size() + " participants; " + (result.outcome() == MatchingEngine.Outcome.IMPOSSIBLE ? "no valid assignment exists" : "none found"));
            throw new MatchingFailedException(message);
        }

        if (request.rematch()) {
            store.supersede(eventId, now);
        }
        int runNumber = store.nextRunNumber(eventId);
        UUID runId = store.insertRun(eventId, runNumber, people.size(), store.exclusions(eventId).size(), organizerId, now,
                request.rematch() ? request.reason().trim() : null);
        List<UUID> givers = new ArrayList<>(people.size());
        List<UUID> receivers = new ArrayList<>(people.size());
        for (int g = 0; g < people.size(); g++) {
            givers.add(people.get(g).userId());
            receivers.add(people.get(result.receiverOf()[g]).userId());
        }
        store.insertAssignments(runId, eventId, givers, receivers);
        notifier.matchingCompleted(eventId, runId, request.rematch());
        if (!request.rematch()) {
            lifecycle.transition(event, EventStatus.MATCHING, organizerId, "Matching started");
            lifecycle.transition(event, EventStatus.ACTIVE, organizerId, "Secret Santa assignments created for " + people.size() + " participants");
        }
        store.audit(eventId, runId, request.rematch() ? "REMATCHED" : "EXECUTED", organizerId,
                people.size() + " participants" + (request.rematch() ? "; reason: " + request.reason().trim() : ""));
        // Counts and run number only: never a pair.
        audit.of(request.rematch() ? AuditAction.REMATCH_EXECUTED : AuditAction.MATCHING_EXECUTED, organizerId)
                .target("EVENT", eventId).organization(event.getOrganizationId()).event(eventId)
                .detail("runNumber", runNumber).detail("participants", people.size())
                .detail("reason", request.rematch() ? request.reason().trim() : null).record();
        return status(eventId, organizerId);
    }

    // ------------------------------------------------------------------ rules

    private Readiness readiness(Event event, boolean dryRun) {
        UUID eventId = event.getId();
        List<MatchingStore.Eligible> people = store.eligible(eventId);
        MatchingStore.Configuration config = store.configuration(eventId);
        int exclusions = store.exclusions(eventId).size();
        int pending = store.countParticipants(eventId, "PENDING_APPROVAL");
        int minimum = Math.max(event.getMinimumParticipants(), config.preventReciprocalPairs() ? 3 : 2);
        List<Issue> issues = new ArrayList<>();
        boolean matched = store.activeRun(eventId).isPresent();

        if (matched) {
            issues.add(new Issue("STATUS", "Matching has already been done for this event", true));
        } else if (event.getStatus() != EventStatus.REGISTRATION_CLOSED) {
            issues.add(new Issue("STATUS", event.getStatus() == EventStatus.REGISTRATION_OPEN
                    ? "Close registration before running the matching"
                    : "Matching needs the event to be in \"Registration closed\" (it is " + event.getStatus().label() + ")", true));
        }
        if (people.size() < minimum) {
            issues.add(new Issue("TOO_FEW", "At least " + minimum + " confirmed participants are needed (there are " + people.size() + ")", true));
        }
        if (pending > 0) {
            issues.add(new Issue("PENDING", pending + " registration(s) still wait for approval and will not be included", false));
        }
        int notReady = store.countOnboardingIncomplete(eventId);
        if (notReady > 0) {
            issues.add(new Issue("ONBOARDING", notReady + " participant(s) have not finished getting ready", false));
        }
        if (event.isRequireWishlist()) {
            int missing = store.countWishlistsIncomplete(eventId);
            if (missing > 0) {
                issues.add(new Issue("WISHLISTS", missing + " participant(s) have not completed their wishlist", false));
            }
        }

        Boolean feasible = null;
        if (dryRun && people.size() >= 2) {
            BiPredicate<Integer, Integer> allowed = rules(eventId, people, config);
            for (int i = 0; i < people.size(); i++) {
                int giver = i;
                boolean anyRecipient = false;
                boolean anyGiver = false;
                for (int j = 0; j < people.size() && !(anyRecipient && anyGiver); j++) {
                    anyRecipient |= j != giver && allowed.test(giver, j);
                    anyGiver |= j != giver && allowed.test(j, giver);
                }
                if (!anyRecipient || !anyGiver) {
                    issues.add(new Issue("NO_OPTIONS", people.get(i).name() + " has no possible " + (!anyRecipient ? "recipient" : "Secret Santa")
                            + " with the current exclusions", true));
                }
            }
            MatchingEngine.Result result = MatchingEngine.solve(people.size(), allowed, config.preventReciprocalPairs(), new SecureRandom());
            feasible = result.outcome() == MatchingEngine.Outcome.FOUND;
            if (!feasible && issues.stream().noneMatch(i -> i.code().equals("NO_OPTIONS"))) {
                issues.add(new Issue("INFEASIBLE", "No valid assignment exists with the current exclusions", true));
            }
        }
        boolean ready = issues.stream().noneMatch(Issue::blocking);
        return new Readiness(ready, people.size(), minimum, pending, exclusions, issues, feasible);
    }

    /** allowed(giver, receiver) over indexes into {@code people}. */
    private BiPredicate<Integer, Integer> rules(UUID eventId, List<MatchingStore.Eligible> people, MatchingStore.Configuration config) {
        Set<String> blocked = new HashSet<>();
        for (MatchingStore.Exclusion e : store.exclusions(eventId)) {
            blocked.add(e.giverUserId() + ":" + e.receiverUserId());
            if (e.mutual()) {
                blocked.add(e.receiverUserId() + ":" + e.giverUserId());
            }
        }
        if (config.useHistoricalExclusions()) {
            blocked.addAll(store.historicalPairs(eventId));
        }
        return (g, r) -> !g.equals(r) && !blocked.contains(people.get(g).userId() + ":" + people.get(r).userId());
    }

    private Configuration configurationView(Event event) {
        MatchingStore.Configuration config = store.configuration(event.getId());
        List<MatchingStore.Exclusion> list = store.exclusions(event.getId());
        Set<UUID> ids = new HashSet<>();
        list.forEach(e -> {
            ids.add(e.giverUserId());
            ids.add(e.receiverUserId());
        });
        Map<UUID, String> names = namesOf(ids);
        List<ExclusionView> views = list.stream()
                .map(e -> new ExclusionView(e.id(), e.giverUserId(), names.getOrDefault(e.giverUserId(), "A member"), e.receiverUserId(),
                        names.getOrDefault(e.receiverUserId(), "A member"), e.mutual(), e.reason(), e.createdAt()))
                .toList();
        boolean editable = !event.getStatus().isTerminal() && event.getStatus() != EventStatus.REVEAL_PENDING;
        return new Configuration(config.preventReciprocalPairs(), config.useHistoricalExclusions(), views, editable);
    }

    private Event organizerEvent(UUID eventId, UUID organizerId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.organizer(event, organizerId);
        return event;
    }

    /** Rules can change until the reveal; after a matching they only affect a rematch. */
    private Event lockedForChanges(UUID eventId, UUID organizerId) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, organizerId);
        if (!context.organizationActive()) {
            throw new BusinessRuleException("This organization is read-only at the moment");
        }
        if (event.getStatus() == EventStatus.DRAFT || event.getStatus().isTerminal() || event.getStatus() == EventStatus.REVEAL_PENDING) {
            throw new BusinessRuleException("Matching rules can't be changed at this stage of the event");
        }
        return event;
    }

    private Map<UUID, String> namesOf(Set<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, MatchingService::nameOf));
    }

    static String nameOf(User user) {
        return user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getFullName();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

package com.wishmas.reveal;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.common.api.ApiError.FieldViolation;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventLifecycle;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.matching.AssignmentService;
import com.wishmas.matching.AssignmentService.CurrentAssignment;
import com.wishmas.notifications.Notifier;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import com.wishmas.reveal.RevealDtos.Candidate;
import com.wishmas.reveal.RevealDtos.Giver;
import com.wishmas.reveal.RevealDtos.Guess;
import com.wishmas.reveal.RevealDtos.Guessing;
import com.wishmas.reveal.RevealDtos.OrganizerView;
import com.wishmas.reveal.RevealDtos.Phase;
import com.wishmas.reveal.RevealDtos.PostReveal;
import com.wishmas.reveal.RevealDtos.Revealed;
import com.wishmas.reveal.RevealDtos.RevealView;
import com.wishmas.reveal.RevealDtos.Settings;
import com.wishmas.reveal.RevealDtos.Summary;
import com.wishmas.reveal.RevealDtos.UpdateSettings;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guess Your Santa and the final reveal.
 *
 * <p>Privacy: before the reveal nothing here names anyone's Secret Santa. A guess is stored as
 * submitted and answered with the same response whether it is right or wrong; correctness is
 * computed only after the reveal and only for the caller's own guesses. After the reveal a caller
 * learns exactly one giver: their own.
 *
 * <p>The reveal itself ({@link #reveal}, {@link #revealIfDue}) runs in one transaction with the
 * event row locked: lifecycle moves, the reveal record and the notifications commit together or not
 * at all, and the {@code event_reveals} primary key makes a repeat a no-op. Matching records are
 * never changed.
 */
@Service
public class RevealService {

    private static final Logger log = LoggerFactory.getLogger(RevealService.class);
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");
    private static final Pattern MANY_NEWLINES = Pattern.compile("\\n{3,}");
    private static final int GUESSES_PER_WINDOW = 20;

    static final String SCHEDULED = "SCHEDULED";
    static final String MANUAL = "MANUAL";

    private final EventRepository events;
    private final EventAccess access;
    private final EventLifecycle lifecycle;
    private final AssignmentService assignments;
    private final EventParticipantRepository participants;
    private final RevealStore store;
    private final Notifier notifier;
    private final RateLimiter limiter;
    private final Clock clock;
    private final AuditLog audit;

    RevealService(
            EventRepository events,
            EventAccess access,
            EventLifecycle lifecycle,
            AssignmentService assignments,
            EventParticipantRepository participants,
            RevealStore store,
            Notifier notifier,
            RateLimiter limiter,
            Clock clock,
            AuditLog audit) {
        this.audit = audit;
        this.events = events;
        this.access = access;
        this.lifecycle = lifecycle;
        this.assignments = assignments;
        this.participants = participants;
        this.store = store;
        this.notifier = notifier;
        this.limiter = limiter;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ reads

    @Transactional(readOnly = true)
    public RevealView view(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        return build(state(event, context, userId, Instant.now(clock)));
    }

    // ------------------------------------------------------------------ guessing

    @Transactional
    public RevealView guess(UUID eventId, UUID userId, UUID guessedUserId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        limiter.hit("reveal:guess", userId.toString(), GUESSES_PER_WINDOW, Duration.ofMinutes(10));
        State s = state(event, context, userId, Instant.now(clock));
        String closed = s.closedReason();
        if (closed != null) {
            throw new BusinessRuleException(closed);
        }
        if (guessedUserId.equals(userId)) {
            throw new FieldValidationException("guessedUserId", "You can't be your own Secret Santa");
        }
        if (!store.isCandidate(s.runId(), guessedUserId)) {
            throw new FieldValidationException("guessedUserId", "Choose someone who is part of this event's draw");
        }
        List<RevealStore.GuessRow> mine = store.guesses(s.runId(), userId);
        if (mine.size() >= s.settings().maxGuesses()) {
            throw new BusinessRuleException(s.settings().maxGuesses() == 1
                    ? "You have already made your guess."
                    : "You have used all " + s.settings().maxGuesses() + " of your guesses.");
        }
        if (mine.stream().anyMatch(g -> g.guessedUserId().equals(guessedUserId))) {
            throw new ConflictException("You have already guessed this person");
        }
        try {
            store.insertGuess(eventId, s.runId(), userId, guessedUserId, mine.size() + 1, Instant.now(clock));
        } catch (DuplicateKeyException ex) {
            throw new ConflictException("That guess was already recorded. Refresh and try again.");
        }
        return build(state(event, context, userId, Instant.now(clock)));
    }

    // ------------------------------------------------------------------ settings

    @Transactional
    public RevealView updateSettings(UUID eventId, UUID userId, UpdateSettings r) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, userId);
        if (!context.organizationActive()) {
            throw new BusinessRuleException("This organization is read-only at the moment.");
        }
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new ConflictException("A cancelled event's reveal cannot be changed");
        }
        Instant now = Instant.now(clock);
        ZoneId zone = ZoneId.of(event.getTimeZone());
        RevealStore.SettingsRow current = store.settings(eventId);
        boolean revealed = store.reveal(eventId).isPresent();
        String message = cleanMessage(r.revealMessage());

        RevealStore.SettingsRow next;
        if (revealed) {
            // The reveal has happened: only the post-reveal behaviour and the message can still change.
            next = new RevealStore.SettingsRow(current.guessingEnabled(), current.maxGuesses(), current.guessDeadline(), current.autoReveal(),
                    message, r.postRevealChat(), r.giftUpdatesAfterReveal(), r.archiveAfterDays(), now);
        } else {
            List<FieldViolation> errors = new ArrayList<>();
            Instant revealAt = toInstant(r.revealAt(), zone);
            Instant deadline = toInstant(r.guessDeadline(), zone);
            if (!Objects.equals(revealAt, event.getRevealScheduledAt()) && revealAt != null) {
                if (!revealAt.isAfter(now)) {
                    errors.add(new FieldViolation("revealAt", "The reveal must be in the future"));
                } else if (event.getGiftExchangeAt() != null && revealAt.isBefore(event.getGiftExchangeAt())) {
                    errors.add(new FieldViolation("revealAt", "The reveal must be on or after the gift exchange"));
                } else if (event.getMatchingScheduledAt() != null && !revealAt.isAfter(event.getMatchingScheduledAt())) {
                    errors.add(new FieldViolation("revealAt", "The reveal must be after matching"));
                }
            }
            if (r.autoReveal() && revealAt == null) {
                errors.add(new FieldViolation("revealAt", "Set a reveal date for an automatic reveal, or choose a manual reveal"));
            }
            if (deadline != null && !Objects.equals(deadline, current.guessDeadline()) && !deadline.isAfter(now)) {
                errors.add(new FieldViolation("guessDeadline", "The guessing deadline must be in the future"));
            }
            if (deadline != null && revealAt != null && !deadline.isBefore(revealAt)) {
                errors.add(new FieldViolation("guessDeadline", "Guessing must close before the reveal"));
            }
            if (!errors.isEmpty()) {
                throw new FieldValidationException(errors);
            }
            if (!Objects.equals(revealAt, event.getRevealScheduledAt())) {
                event.rescheduleReveal(revealAt);
                events.saveAndFlush(event);
            }
            next = new RevealStore.SettingsRow(r.guessingEnabled(), r.maxGuesses(), deadline, r.autoReveal(),
                    message, r.postRevealChat(), r.giftUpdatesAfterReveal(), r.archiveAfterDays(), now);
        }
        store.saveSettings(eventId, next, userId, now);
        return build(state(event, context, userId, now));
    }

    // ------------------------------------------------------------------ reveal engine

    /** Manual reveal by an organizer. Repeating it after the reveal returns the revealed state. */
    @Transactional
    public RevealView reveal(UUID eventId, UUID userId) {
        Event event = events.lockById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.organizer(event, userId);
        if (!context.organizationActive()) {
            throw new BusinessRuleException("This organization is read-only at the moment.");
        }
        perform(event, MANUAL, userId);
        return build(state(event, context, userId, Instant.now(clock)));
    }

    /** Scheduled reveal. Re-checks everything under the row lock; returns whether it revealed. */
    @Transactional
    public boolean revealIfDue(UUID eventId) {
        Event event = events.lockById(eventId).orElse(null);
        if (event == null || !store.organizationActive(event.getOrganizationId())) {
            return false;
        }
        Instant now = Instant.now(clock);
        RevealStore.SettingsRow s = store.settings(eventId);
        boolean due = s.autoReveal() && event.getRevealScheduledAt() != null && !event.getRevealScheduledAt().isAfter(now);
        if (!due || store.reveal(eventId).isPresent()
                || (event.getStatus() != EventStatus.ACTIVE && event.getStatus() != EventStatus.REVEAL_PENDING)) {
            return false;
        }
        perform(event, SCHEDULED, null);
        return true;
    }

    /** ACTIVE → REVEAL_PENDING once guessing has closed (deadline or reveal time passed). */
    @Transactional
    public boolean closeGuessingIfDue(UUID eventId) {
        Event event = events.lockById(eventId).orElse(null);
        if (event == null || event.getStatus() != EventStatus.ACTIVE) {
            return false;
        }
        Instant closesAt = closesAt(store.settings(eventId), event);
        if (closesAt == null || Instant.now(clock).isBefore(closesAt)) {
            return false;
        }
        lifecycle.transition(event, EventStatus.REVEAL_PENDING, null, "Guessing closed; waiting for the reveal");
        return true;
    }

    private void perform(Event event, String trigger, UUID actorId) {
        UUID eventId = event.getId();
        if (store.reveal(eventId).isPresent() || event.getStatus() == EventStatus.COMPLETED) {
            return; // idempotent: already revealed
        }
        if (event.getStatus() != EventStatus.ACTIVE && event.getStatus() != EventStatus.REVEAL_PENDING) {
            throw new ConflictException("A " + event.getStatus().label() + " event cannot be revealed");
        }
        UUID runId = assignments.activeRunId(eventId)
                .orElseThrow(() -> new BusinessRuleException("Matching has not been completed for this event"));
        int count = store.assignmentCount(runId);
        if (count < 2) {
            throw new BusinessRuleException("The draw has no assignments to reveal");
        }
        boolean manual = MANUAL.equals(trigger);
        if (event.getStatus() == EventStatus.ACTIVE) {
            lifecycle.transition(event, EventStatus.REVEAL_PENDING, actorId, manual ? "Reveal started by an organizer" : "Reveal started at its scheduled time");
        }
        lifecycle.transition(event, EventStatus.COMPLETED, actorId, manual ? "Revealed by an organizer" : "Revealed at its scheduled time");
        if (!store.insertReveal(eventId, runId, trigger, actorId, Instant.now(clock), count)) {
            throw new ConflictException("This event has already been revealed");
        }
        notifier.finalReveal(eventId);
        audit.of(manual ? AuditAction.EVENT_REVEALED : AuditAction.EVENT_REVEALED_SCHEDULED, actorId)
                .target("EVENT", eventId).organization(event.getOrganizationId()).event(eventId)
                .detail("participants", count).record();
        log.info("Event {} revealed ({}, {} participants)", eventId, trigger, count);
    }

    // ------------------------------------------------------------------ view building

    private record State(
            Event event,
            EventAccess.Context context,
            UUID userId,
            Instant now,
            RevealStore.SettingsRow settings,
            Optional<RevealStore.RevealRow> reveal,
            UUID runId,
            boolean approved,
            Optional<CurrentAssignment> mine,
            Instant closesAt) {

        boolean revealed() {
            return reveal.isPresent();
        }

        boolean hasSanta() {
            return mine.isPresent();
        }

        /** Null when the caller may guess now; otherwise why not. */
        String closedReason() {
            EventStatus status = event.getStatus();
            if (!settings.guessingEnabled()) {
                return "The organizer has turned guessing off for this event.";
            }
            if (revealed()) {
                return "The reveal has happened, so guessing is closed.";
            }
            if (runId == null || status == EventStatus.CANCELLED || !status.isMatchingOrLater() || status == EventStatus.MATCHING) {
                return "Guessing opens once names have been drawn.";
            }
            if (status != EventStatus.ACTIVE || (closesAt != null && !now.isBefore(closesAt))) {
                return "Guessing has closed. The reveal is coming soon.";
            }
            if (!context.organizationActive()) {
                return "This organization is read-only at the moment.";
            }
            if (!hasSanta()) {
                return approved ? "You joined after the draw, so there is no Secret Santa to guess." : "Only participants in the draw can guess.";
            }
            return null;
        }
    }

    private State state(Event event, EventAccess.Context context, UUID userId, Instant now) {
        UUID eventId = event.getId();
        RevealStore.SettingsRow settings = store.settings(eventId);
        Optional<RevealStore.RevealRow> reveal = store.reveal(eventId);
        UUID runId = reveal.map(RevealStore.RevealRow::runId).orElse(null);
        if (runId == null && event.getStatus() != EventStatus.CANCELLED) {
            runId = assignments.activeRunId(eventId).orElse(null);
        }
        boolean approved = participants.findByEventIdAndUserId(eventId, userId)
                .map(p -> p.getStatus() == ParticipantStatus.APPROVED)
                .orElse(false);
        UUID run = runId;
        Optional<CurrentAssignment> mine = approved && run != null
                ? assignments.assignmentOfReceiver(eventId, userId).filter(a -> a.runId().equals(run))
                : Optional.empty();
        return new State(event, context, userId, now, settings, reveal, runId, approved, mine, closesAt(settings, event));
    }

    private RevealView build(State s) {
        Event event = s.event();
        RevealStore.SettingsRow settings = s.settings();
        EventStatus status = event.getStatus();
        boolean revealed = s.revealed();

        // The caller's Santa is looked up only once the reveal has happened.
        UUID giverId = revealed ? s.mine().map(CurrentAssignment::giverUserId).orElse(null) : null;

        List<Guess> myGuesses = new ArrayList<>();
        Set<UUID> guessed = new HashSet<>();
        if (s.runId() != null && s.hasSanta()) {
            for (RevealStore.GuessRow g : store.guesses(s.runId(), s.userId())) {
                guessed.add(g.guessedUserId());
                myGuesses.add(new Guess(g.guessedUserId(), g.name(), g.hasAvatar(), g.attemptNo(), g.createdAt(),
                        revealed ? Boolean.valueOf(g.guessedUserId().equals(giverId)) : null));
            }
        }
        String closedReason = s.closedReason();
        boolean open = closedReason == null;
        List<Candidate> candidates = open && myGuesses.size() < settings.maxGuesses()
                ? store.candidates(s.runId(), s.userId()).stream()
                        .filter(p -> !guessed.contains(p.userId()))
                        .map(p -> new Candidate(p.userId(), p.name(), p.hasAvatar()))
                        .toList()
                : List.of();
        Guessing guessing = new Guessing(settings.guessingEnabled(), open, closedReason, s.closesAt(), settings.maxGuesses(),
                myGuesses.size(), myGuesses, candidates);

        Phase phase;
        if (revealed) {
            phase = Phase.REVEALED;
        } else if (s.runId() == null || (status != EventStatus.ACTIVE && status != EventStatus.REVEAL_PENDING)) {
            phase = Phase.NOT_READY;
        } else if (status == EventStatus.ACTIVE && settings.guessingEnabled() && (s.closesAt() == null || s.now().isBefore(s.closesAt()))) {
            phase = Phase.GUESSING;
        } else {
            phase = Phase.WAITING;
        }

        Revealed revealedView = null;
        PostReveal postReveal = null;
        Summary summary = null;
        if (revealed) {
            RevealStore.RevealRow r = s.reveal().get();
            Giver giver = giverId == null ? null : store.person(giverId)
                    .map(p -> new Giver(p.userId(), p.name(), p.username(), p.bio(), p.hasAvatar()))
                    .orElse(null);
            Boolean right = myGuesses.isEmpty() ? null : myGuesses.stream().anyMatch(g -> Boolean.TRUE.equals(g.correct()));
            revealedView = new Revealed(r.revealedAt(), r.trigger(), settings.revealMessage(), giver, right);
            Instant archivesAt = settings.archiveAfterDays() == null ? null : r.revealedAt().plus(Duration.ofDays(settings.archiveAfterDays()));
            postReveal = new PostReveal(settings.postRevealChat(), settings.giftUpdatesAfterReveal(), r.archivedAt() != null, r.archivedAt(), archivesAt);
            summary = summary(r.runId(), r.participantCount(), true);
        }

        OrganizerView organizer = null;
        if (s.context().isOrganizer()) {
            String blocked = revealBlockedReason(s);
            boolean canEdit = s.context().organizationActive() && status != EventStatus.CANCELLED;
            Summary stats = summary != null ? summary
                    : s.runId() == null ? null : summary(s.runId(), store.assignmentCount(s.runId()), false);
            organizer = new OrganizerView(settingsView(settings, event), blocked == null, blocked, canEdit, stats);
        }

        return new RevealView(
                event.getId(),
                event.getName(),
                status.name(),
                event.getTimeZone(),
                phase,
                event.getRevealScheduledAt(),
                settings.autoReveal(),
                s.approved(),
                s.hasSanta(),
                guessing,
                revealedView,
                postReveal,
                summary,
                organizer);
    }

    private Summary summary(UUID runId, int participantCount, boolean revealed) {
        RevealStore.GiftCounts gifts = store.giftCounts(runId);
        return new Summary(participantCount, gifts.delivered(), gifts.exchanged(), store.guessers(runId),
                revealed ? Integer.valueOf(store.correctGuessers(runId)) : null);
    }

    private static String revealBlockedReason(State s) {
        EventStatus status = s.event().getStatus();
        if (s.revealed()) {
            return "This event has already been revealed.";
        }
        if (!s.context().organizationActive()) {
            return "This organization is read-only at the moment.";
        }
        if (status != EventStatus.ACTIVE && status != EventStatus.REVEAL_PENDING) {
            return "The reveal is possible once names are drawn and the event is active (this one is " + status.label() + ").";
        }
        if (s.runId() == null) {
            return "Run matching first.";
        }
        return null;
    }

    private static Settings settingsView(RevealStore.SettingsRow s, Event event) {
        return new Settings(s.guessingEnabled(), s.maxGuesses(), s.guessDeadline(), s.autoReveal(), event.getRevealScheduledAt(),
                s.revealMessage(), s.postRevealChat(), s.giftUpdatesAfterReveal(), s.archiveAfterDays(), s.updatedAt());
    }

    /** Guessing closes at the organizer's deadline, or at the reveal time, whichever comes first. */
    static Instant closesAt(RevealStore.SettingsRow settings, Event event) {
        Instant deadline = settings.guessDeadline();
        Instant revealAt = event.getRevealScheduledAt();
        if (deadline == null) {
            return revealAt;
        }
        return revealAt == null || deadline.isBefore(revealAt) ? deadline : revealAt;
    }

    private static Instant toInstant(LocalDateTime local, ZoneId zone) {
        return local == null ? null : local.atZone(zone).toInstant();
    }

    static String cleanMessage(String raw) {
        if (raw == null) {
            return null;
        }
        String text = CONTROL.matcher(raw.replace("\r\n", "\n").replace('\r', '\n')).replaceAll("");
        text = MANY_NEWLINES.matcher(text).replaceAll("\n\n").strip();
        return text.isEmpty() ? null : text;
    }
}

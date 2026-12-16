package com.wishmas.notifications;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Persistent, server-side reminders.
 *
 * <p><b>Planning.</b> The desired reminders of an event are derived from its dates and status
 * (registration closing, wishlist completion, gift deadline, gift exchange, and the "registration is
 * open" invitation). Offsets ("1 day before") are applied in the event's own time zone, so they
 * stay correct across daylight-saving changes. Missing rows are inserted (idempotent thanks to the
 * unique (event, type, due_at)); scheduled rows that no longer match — dates moved, event cancelled,
 * stage passed — are CANCELLED. Recurring reminders are several occurrences of one type; users on
 * the MINIMAL frequency only get the last one.
 *
 * <p><b>Execution.</b> Due rows are claimed with FOR UPDATE SKIP LOCKED and a lease, re-validated
 * against the current plan, and turned into notifications whose dedupe key is the reminder id, so a
 * retry after a crash never notifies anyone twice. Failures are retried with back-off up to
 * {@code max-attempts}, then FAILED with the error type recorded. A reminder is never sent after the
 * moment it is about.
 */
@Component
class ReminderEngine {

    private static final Logger log = LoggerFactory.getLogger(ReminderEngine.class);
    private static final Duration LEASE = Duration.ofMinutes(10);

    enum Type { EVENT_INVITATION, REGISTRATION_CLOSING, WISHLIST_INCOMPLETE, GIFT_DEADLINE, GIFT_EXCHANGE }

    record Planned(Type type, Instant dueAt, Instant targetAt, boolean finalOccurrence) {}

    private record EventRow(UUID id, String status, ZoneId zone, Instant registrationClosesAt, Instant matchingAt, Instant purchaseDeadline,
                            Instant exchangeAt, Instant openedAt) {}

    private record Claimed(UUID id, UUID eventId, Type type, Instant dueAt, Instant targetAt, boolean finalOccurrence, int attempts) {}

    private final JdbcTemplate jdbc;
    private final Notifier notifier;
    private final NotificationService notifications;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final boolean enabled;
    private final int maxAttempts;

    ReminderEngine(
            JdbcTemplate jdbc,
            Notifier notifier,
            NotificationService notifications,
            TransactionTemplate tx,
            Clock clock,
            @Value("${wishmas.notifications.jobs-enabled:true}") boolean enabled,
            @Value("${wishmas.notifications.max-attempts:5}") int maxAttempts) {
        this.jdbc = jdbc;
        this.notifier = notifier;
        this.notifications = notifications;
        this.tx = tx;
        this.clock = clock;
        this.enabled = enabled;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${wishmas.notifications.reminder-interval:60s}", initialDelayString = "${wishmas.notifications.initial-delay:30s}")
    void tick() {
        if (!enabled) {
            return;
        }
        Instant now = Instant.now(clock);
        try {
            planAll(now);
        } catch (RuntimeException ex) {
            log.error("Reminder planning failed ({})", ex.getClass().getSimpleName(), ex);
        }
        try {
            processDue(now);
        } catch (RuntimeException ex) {
            log.error("Reminder processing failed ({})", ex.getClass().getSimpleName(), ex);
        }
    }

    // ------------------------------------------------------------------ planning

    void planAll(Instant now) {
        // Reminders of events that are no longer running are obsolete.
        jdbc.update("""
                update reminder_schedules r set status = 'CANCELLED', last_error = 'event no longer running'
                from events e where e.id = r.event_id and r.status = 'SCHEDULED' and e.status in ('DRAFT', 'CANCELLED', 'COMPLETED')
                """);
        for (EventRow event : runningEvents()) {
            sync(event, now);
        }
    }

    private List<EventRow> runningEvents() {
        return jdbc.query("""
                select e.id, e.status, e.time_zone, e.registration_closes_at, e.matching_scheduled_at, e.gift_purchase_deadline, e.gift_exchange_at,
                       (select max(c.occurred_at) from event_status_changes c where c.event_id = e.id and c.to_status = 'REGISTRATION_OPEN')
                from events e
                join organizations o on o.id = e.organization_id and o.status = 'ACTIVE'
                where e.status in ('UPCOMING', 'REGISTRATION_OPEN', 'REGISTRATION_CLOSED', 'MATCHING', 'ACTIVE', 'REVEAL_PENDING')
                """, (rs, i) -> new EventRow(rs.getObject(1, UUID.class), rs.getString(2), zone(rs.getString(3)), instant(rs.getTimestamp(4)),
                instant(rs.getTimestamp(5)), instant(rs.getTimestamp(6)), instant(rs.getTimestamp(7)), instant(rs.getTimestamp(8))));
    }

    private Optional<EventRow> runningEvent(UUID eventId) {
        return runningEvents().stream().filter(e -> e.id().equals(eventId)).findFirst();
    }

    private void sync(EventRow event, Instant now) {
        List<Planned> plan = plan(event, now);
        for (Planned p : plan) {
            jdbc.update("""
                    insert into reminder_schedules (id, event_id, type, due_at, target_at, final_occurrence) values (?, ?, ?, ?, ?, ?)
                    on conflict (event_id, type, due_at) do nothing
                    """, UUID.randomUUID(), event.id(), p.type().name(), Timestamp.from(p.dueAt()), Timestamp.from(p.targetAt()), p.finalOccurrence());
        }
        List<Object[]> scheduled = jdbc.query("select id, type, due_at from reminder_schedules where event_id = ? and status = 'SCHEDULED'",
                (rs, i) -> new Object[] {rs.getObject(1, UUID.class), rs.getString(2), rs.getTimestamp(3).toInstant()}, event.id());
        for (Object[] row : scheduled) {
            boolean wanted = plan.stream().anyMatch(p -> p.type().name().equals(row[1]) && p.dueAt().equals(row[2]));
            if (!wanted) {
                jdbc.update("update reminder_schedules set status = 'CANCELLED', last_error = 'no longer applicable' where id = ? and status = 'SCHEDULED'", row[0]);
            }
        }
    }

    /** What should be scheduled for this event right now. */
    List<Planned> plan(EventRow e, Instant now) {
        List<Planned> plan = new ArrayList<>();
        String s = e.status();
        if (s.equals("REGISTRATION_OPEN") && e.openedAt() != null) {
            Instant target = e.registrationClosesAt() != null ? e.registrationClosesAt() : e.openedAt().plus(Duration.ofDays(30));
            add(plan, now, Type.EVENT_INVITATION, target, List.of(e.openedAt()));
        }
        if ((s.equals("UPCOMING") || s.equals("REGISTRATION_OPEN")) && e.registrationClosesAt() != null) {
            add(plan, now, Type.REGISTRATION_CLOSING, e.registrationClosesAt(), List.of(daysBefore(e.registrationClosesAt(), 1, e.zone())));
        }
        if (s.equals("REGISTRATION_OPEN") || s.equals("REGISTRATION_CLOSED")) {
            Instant anchor = e.matchingAt() != null ? e.matchingAt() : e.registrationClosesAt();
            if (anchor != null) {
                add(plan, now, Type.WISHLIST_INCOMPLETE, anchor, List.of(daysBefore(anchor, 3, e.zone()), daysBefore(anchor, 1, e.zone())));
            }
        }
        if (s.equals("ACTIVE") && e.purchaseDeadline() != null) {
            add(plan, now, Type.GIFT_DEADLINE, e.purchaseDeadline(),
                    List.of(daysBefore(e.purchaseDeadline(), 3, e.zone()), daysBefore(e.purchaseDeadline(), 1, e.zone())));
        }
        if ((s.equals("ACTIVE") || s.equals("REVEAL_PENDING")) && e.exchangeAt() != null) {
            add(plan, now, Type.GIFT_EXCHANGE, e.exchangeAt(), List.of(daysBefore(e.exchangeAt(), 1, e.zone())));
        }
        return plan;
    }

    /**
     * Adds the occurrences that still make sense: none once the target passed, and of the occurrences
     * already due only the latest (so a late-created event does not fire three reminders at once).
     */
    private static void add(List<Planned> plan, Instant now, Type type, Instant target, List<Instant> dueTimes) {
        if (!target.isAfter(now)) {
            return;
        }
        List<Instant> sorted = dueTimes.stream().sorted(Comparator.naturalOrder()).toList();
        Instant last = sorted.getLast();
        Instant latestPast = sorted.stream().filter(d -> !d.isAfter(now)).reduce((a, b) -> b).orElse(null);
        for (Instant due : sorted) {
            if (!due.isAfter(now) && !due.equals(latestPast)) {
                continue;
            }
            plan.add(new Planned(type, due, target, due.equals(last)));
        }
    }

    static Instant daysBefore(Instant at, int days, ZoneId zone) {
        return at.atZone(zone).minusDays(days).toInstant();
    }

    // ------------------------------------------------------------------ execution

    void processDue(Instant now) {
        List<Claimed> claimed = jdbc.query("""
                update reminder_schedules r set status = 'PROCESSING', locked_until = ?, attempts = r.attempts + 1
                where r.id in (
                    select id from reminder_schedules
                    where (status = 'SCHEDULED' and due_at <= ? and (locked_until is null or locked_until <= ?))
                       or (status = 'PROCESSING' and locked_until < ?)
                    order by due_at limit 20
                    for update skip locked)
                returning r.id, r.event_id, r.type, r.due_at, r.target_at, r.final_occurrence, r.attempts
                """, (rs, i) -> new Claimed(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), Type.valueOf(rs.getString(3)),
                rs.getTimestamp(4).toInstant(), rs.getTimestamp(5).toInstant(), rs.getBoolean(6), rs.getInt(7)),
                Timestamp.from(now.plus(LEASE)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now));
        for (Claimed c : claimed) {
            try {
                Integer recipients = tx.execute(status -> run(c, Instant.now(clock)));
                if (recipients == null) {
                    jdbc.update("update reminder_schedules set status = 'CANCELLED', locked_until = null, last_error = 'no longer applicable', processed_at = ? where id = ?",
                            Timestamp.from(Instant.now(clock)), c.id());
                } else {
                    jdbc.update("update reminder_schedules set status = 'DONE', locked_until = null, last_error = null, recipients = ?, processed_at = ? where id = ?",
                            recipients, Timestamp.from(Instant.now(clock)), c.id());
                }
            } catch (RuntimeException ex) {
                String error = ex.getClass().getSimpleName();
                if (c.attempts() >= maxAttempts) {
                    jdbc.update("update reminder_schedules set status = 'FAILED', locked_until = null, last_error = ? where id = ?", error, c.id());
                    log.error("Reminder {} failed permanently ({})", c.id(), error);
                } else {
                    Instant retryAt = Instant.now(clock).plus(Duration.ofMinutes(5L * c.attempts()));
                    jdbc.update("update reminder_schedules set status = 'SCHEDULED', locked_until = ?, last_error = ? where id = ?",
                            Timestamp.from(retryAt), error, c.id());
                    log.warn("Reminder {} failed (attempt {}, {}); retrying", c.id(), c.attempts(), error);
                }
            }
        }
    }

    /** Sends one reminder. Returns the number of recipients, or null if it is obsolete. */
    private Integer run(Claimed c, Instant now) {
        if (!c.targetAt().isAfter(now)) {
            return null;
        }
        EventRow event = runningEvent(c.eventId()).orElse(null);
        if (event == null || plan(event, c.dueAt().minusMillis(1)).stream().noneMatch(p -> p.type() == c.type() && p.dueAt().equals(c.dueAt()))) {
            return null;
        }
        Notifier.EventInfo info = notifier.event(c.eventId()).orElse(null);
        if (info == null) {
            return null;
        }
        String when = info.format(c.targetAt());
        String key = "reminder:" + c.id();
        int count = 0;
        for (UUID user : recipients(c)) {
            NotificationRequest request = switch (c.type()) {
                case EVENT_INVITATION -> new NotificationRequest(user, NotificationType.EVENT_INVITATION, "You're invited: " + info.name(),
                        "Registration for " + info.name() + " is open. Join before " + when + ".", info.path(""), c.eventId(), key, null, null);
                case REGISTRATION_CLOSING -> new NotificationRequest(user, NotificationType.REGISTRATION_CLOSING, "Registration closes soon: " + info.name(),
                        "Registration for " + info.name() + " closes " + when + ". Join now if you'd like to take part.", info.path(""), c.eventId(), key, null,
                        c.finalOccurrence());
                case WISHLIST_INCOMPLETE -> new NotificationRequest(user, NotificationType.WISHLIST_REMINDER, "Finish your wishlist for " + info.name(),
                        "Help your Secret Santa: complete your wishlist before " + when + ".", info.path("wishlist"), c.eventId(), key, null, c.finalOccurrence());
                case GIFT_DEADLINE -> new NotificationRequest(user, NotificationType.GIFT_DEADLINE, "Gift deadline approaching: " + info.name(),
                        "Please get your gift by " + when + ".", info.path("gift"), c.eventId(), key, null, c.finalOccurrence());
                case GIFT_EXCHANGE -> new NotificationRequest(user, NotificationType.GIFT_EXCHANGE, "Gift exchange coming up: " + info.name(),
                        "The gift exchange is on " + when + ". Make sure your gift is ready.", info.path("gift"), c.eventId(), key, null, c.finalOccurrence());
            };
            if (notifications.send(request)) {
                count++;
            }
        }
        return count;
    }

    private List<UUID> recipients(Claimed c) {
        return switch (c.type()) {
            // Active organization members who never registered (people who withdrew, were rejected or removed are left alone).
            case EVENT_INVITATION, REGISTRATION_CLOSING -> uuids("""
                    select m.user_id from memberships m join events e on e.organization_id = m.organization_id
                    where e.id = ? and m.status = 'ACTIVE'
                      and not exists (select 1 from event_participants p where p.event_id = e.id and p.user_id = m.user_id)
                    """, c.eventId());
            case WISHLIST_INCOMPLETE -> uuids("""
                    select p.user_id from event_participants p
                    left join event_wishlists w on w.participant_id = p.id
                    where p.event_id = ? and p.status = 'APPROVED' and (w.id is null or w.completed_at is null)
                    """, c.eventId());
            case GIFT_DEADLINE -> uuids("""
                    select a.giver_user_id from matching_assignments a
                    join event_participants p on p.event_id = a.event_id and p.user_id = a.giver_user_id and p.status = 'APPROVED'
                    left join gifts g on g.assignment_id = a.id
                    where a.event_id = ? and a.active
                      and (g.id is null or g.status in ('NOT_STARTED', 'PLANNING', 'SELECTED'))
                    """, c.eventId());
            case GIFT_EXCHANGE -> uuids("""
                    select a.giver_user_id from matching_assignments a
                    join event_participants p on p.event_id = a.event_id and p.user_id = a.giver_user_id and p.status = 'APPROVED'
                    where a.event_id = ? and a.active
                    """, c.eventId());
        };
    }

    private List<UUID> uuids(String sql, UUID eventId) {
        return jdbc.query(sql, (rs, i) -> rs.getObject(1, UUID.class), eventId);
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    private static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (RuntimeException ex) {
            return ZoneId.of("UTC");
        }
    }
}

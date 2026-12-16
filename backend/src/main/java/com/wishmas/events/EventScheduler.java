package com.wishmas.events;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Applies the two time-driven moves on the server, whether or not anyone has the site open:
 * UPCOMING → REGISTRATION_OPEN at {@code registration_opens_at}, and REGISTRATION_OPEN →
 * REGISTRATION_CLOSED at {@code registration_closes_at}.
 *
 * <p>Each move is ONE guarded SQL statement ({@code UPDATE … WHERE status = X AND time <= now})
 * that also writes the history row. That makes it:
 * <ul>
 *   <li>idempotent: a second run (or a run after a restart) finds nothing left to move;
 *   <li>safe with several backend instances without a distributed lock: PostgreSQL row locks let
 *       only one statement move a given row, and the other re-checks the WHERE and skips it;
 *   <li>safe against a concurrent organizer action (same row lock; the version is bumped so a stale
 *       JPA write fails instead of overwriting).
 * </ul>
 * The schedule lives in PostgreSQL, not in in-memory timers, so nothing is lost on restart. Matching
 * is never started automatically (the matching phase decides that). "Approaching milestone" flags are
 * computed when an event is read (see the dashboard), so they need no job.
 */
@Component
class EventScheduler {

    private static final Logger log = LoggerFactory.getLogger(EventScheduler.class);

    private static final String OPEN = """
            WITH moved AS (
                UPDATE events e SET status = 'REGISTRATION_OPEN', version = e.version + 1
                WHERE e.status = 'UPCOMING' AND e.registration_opens_at <= ?
                  AND EXISTS (SELECT 1 FROM organizations o WHERE o.id = e.organization_id AND o.status = 'ACTIVE')
                RETURNING e.id)
            INSERT INTO event_status_changes (id, event_id, from_status, to_status, actor_user_id, reason, override_used, occurred_at)
            SELECT gen_random_uuid(), id, 'UPCOMING', 'REGISTRATION_OPEN', NULL, 'Registration opened at its scheduled time', false, ? FROM moved
            """;

    private static final String CLOSE = """
            WITH moved AS (
                UPDATE events e SET status = 'REGISTRATION_CLOSED', version = e.version + 1
                WHERE e.status = 'REGISTRATION_OPEN' AND e.registration_closes_at <= ?
                RETURNING e.id)
            INSERT INTO event_status_changes (id, event_id, from_status, to_status, actor_user_id, reason, override_used, occurred_at)
            SELECT gen_random_uuid(), id, 'REGISTRATION_OPEN', 'REGISTRATION_CLOSED', NULL, 'Registration closed at its scheduled time', false, ? FROM moved
            """;

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final boolean enabled;

    EventScheduler(JdbcTemplate jdbc, Clock clock, @Value("${wishmas.events.scheduler-enabled:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${wishmas.events.scheduler-interval:60s}", initialDelayString = "${wishmas.events.scheduler-initial-delay:20s}")
    void tick() {
        if (!enabled) {
            return;
        }
        try {
            runOnce(Instant.now(clock));
        } catch (RuntimeException ex) {
            // Never let one failed run stop the schedule; the next run retries (the moves are idempotent).
            log.error("Event schedule run failed ({})", ex.getClass().getSimpleName(), ex);
        }
    }

    /**
     * Applies every due move as of {@code now}; each statement is atomic on its own. An event whose
     * whole registration window passed while it waited (e.g. the organization was archived) is opened
     * and then closed in the same run, so the history shows both moves. Returns how many events moved.
     */
    public Result runOnce(Instant now) {
        Timestamp at = Timestamp.from(now);
        int opened = jdbc.update(OPEN, at, at);
        int closed = jdbc.update(CLOSE, at, at);
        if (opened + closed > 0) {
            log.info("Event schedule: opened registration for {} and closed it for {} events", opened, closed);
        }
        return new Result(opened, closed);
    }

    record Result(int opened, int closed) {}
}

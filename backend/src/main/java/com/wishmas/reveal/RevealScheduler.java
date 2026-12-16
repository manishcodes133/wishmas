package com.wishmas.reveal;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Time-driven reveal moves, kept in PostgreSQL so nothing is lost on restart:
 * <ol>
 *   <li>automatic reveals whose time has come (ACTIVE / REVEAL_PENDING → COMPLETED);
 *   <li>ACTIVE → REVEAL_PENDING once guessing has closed (deadline or reveal time passed);
 *   <li>archiving revealed events after the organizer's configured number of days.
 * </ol>
 * Each event is handled in its own transaction under its row lock and re-checked there, so several
 * backend instances, a restart or a concurrent manual reveal cannot reveal an event twice.
 */
@Component
class RevealScheduler {

    private static final Logger log = LoggerFactory.getLogger(RevealScheduler.class);
    private static final int BATCH = 50;

    private final RevealService reveals;
    private final RevealStore store;
    private final Clock clock;
    private final boolean enabled;

    RevealScheduler(RevealService reveals, RevealStore store, Clock clock, @Value("${wishmas.reveal.scheduler-enabled:true}") boolean enabled) {
        this.reveals = reveals;
        this.store = store;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${wishmas.reveal.scheduler-interval:60s}", initialDelayString = "${wishmas.reveal.scheduler-initial-delay:30s}")
    void tick() {
        if (!enabled) {
            return;
        }
        Instant now = Instant.now(clock);
        int revealed = 0;
        int closed = 0;
        for (UUID eventId : store.dueReveals(now, BATCH)) {
            try {
                if (reveals.revealIfDue(eventId)) {
                    revealed++;
                }
            } catch (RuntimeException ex) {
                // One event failing must not stop the others; the next run retries it.
                log.warn("Scheduled reveal of event {} failed ({}: {})", eventId, ex.getClass().getSimpleName(), ex.getMessage());
            }
        }
        for (UUID eventId : store.dueGuessClose(now, BATCH)) {
            try {
                if (reveals.closeGuessingIfDue(eventId)) {
                    closed++;
                }
            } catch (RuntimeException ex) {
                log.warn("Closing guessing for event {} failed ({}: {})", eventId, ex.getClass().getSimpleName(), ex.getMessage());
            }
        }
        int archived = 0;
        try {
            archived = store.archiveDue(now);
        } catch (RuntimeException ex) {
            log.error("Archiving revealed events failed ({})", ex.getClass().getSimpleName(), ex);
        }
        if (revealed + closed + archived > 0) {
            log.info("Reveal schedule: revealed {}, closed guessing for {}, archived {} events", revealed, closed, archived);
        }
    }
}

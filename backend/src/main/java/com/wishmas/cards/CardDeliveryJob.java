package com.wishmas.cards;

import com.wishmas.notifications.Notifier;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Delivers scheduled greeting cards when they are due. Rows are claimed with {@code FOR UPDATE SKIP
 * LOCKED}, so several backend instances can run this job. A card is cancelled instead of delivered
 * when its event was cancelled, cards were switched off, or either person is no longer an approved
 * participant. Delivery and its notification commit together.
 */
@Component
class CardDeliveryJob {

    private static final Logger log = LoggerFactory.getLogger(CardDeliveryJob.class);

    private record Due(UUID id, UUID eventId, UUID senderId, UUID recipientId, boolean anonymous, boolean deliverable) {}

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Notifier notifier;
    private final CardService cards;
    private final boolean enabled;

    CardDeliveryJob(JdbcTemplate jdbc, TransactionTemplate tx, Notifier notifier, CardService cards,
            @Value("${wishmas.cards.delivery-enabled:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.notifier = notifier;
        this.cards = cards;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${wishmas.cards.delivery-interval:60s}", initialDelayString = "${wishmas.cards.initial-delay:45s}")
    void deliverDue() {
        if (!enabled) {
            return;
        }
        try {
            Integer handled;
            do {
                handled = tx.execute(status -> batch());
            } while (handled != null && handled == 50);
        } catch (RuntimeException ex) {
            log.warn("Greeting card delivery failed: {}", ex.getClass().getSimpleName());
        }
    }

    private int batch() {
        List<Due> due = jdbc.query("""
                select c.id, c.event_id, c.sender_user_id, c.recipient_user_id, c.anonymous,
                       e.status not in ('CANCELLED', 'DRAFT')
                       and coalesce((select a.enabled from event_activities a where a.event_id = c.event_id and a.activity = 'GREETING_CARDS'), false)
                       and exists (select 1 from event_participants p where p.event_id = c.event_id and p.user_id = c.sender_user_id and p.status = 'APPROVED')
                       and exists (select 1 from event_participants p where p.event_id = c.event_id and p.user_id = c.recipient_user_id and p.status = 'APPROVED')
                from greeting_cards c join events e on e.id = c.event_id
                where c.status = 'SCHEDULED' and c.deliver_at <= now()
                order by c.deliver_at
                limit 50
                for update of c skip locked
                """, (rs, i) -> new Due(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), rs.getObject(4, UUID.class),
                rs.getBoolean(5), rs.getBoolean(6)));
        for (Due card : due) {
            if (card.deliverable()) {
                jdbc.update("update greeting_cards set status = 'DELIVERED', delivered_at = now(), attempts = attempts + 1 where id = ?", card.id());
                notifier.greetingCard(card.eventId(), card.id(), card.recipientId(), card.anonymous() ? "Someone" : cards.senderName(card.senderId()));
            } else {
                jdbc.update("update greeting_cards set status = 'CANCELLED', attempts = attempts + 1 where id = ?", card.id());
            }
        }
        return due.size();
    }
}

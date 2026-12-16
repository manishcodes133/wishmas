package com.wishmas.cards;

import com.wishmas.cards.CardDtos.CardSettings;
import com.wishmas.cards.CardDtos.Person;
import com.wishmas.cards.CardDtos.ReceivedCard;
import com.wishmas.cards.CardDtos.SendCard;
import com.wishmas.cards.CardDtos.SentCard;
import com.wishmas.cards.CardDtos.Status;
import com.wishmas.cards.CardDtos.Template;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.games.ActivityAccess;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.ActivityAccess.Context;
import com.wishmas.games.ActivityAccess.Settings;
import com.wishmas.games.GameCatalog;
import com.wishmas.notifications.Notifier;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Digital greeting cards between approved participants of one event: a template, a message, the
 * sender's name or (when the organizers allow it) no name, delivered now or at a chosen time.
 *
 * <p>An anonymous card's sender is stored (to show it in their own "sent" list and for limits) but
 * never returned to the recipient, in the notification neither.
 */
@Service
public class CardService {

    static final Duration MIN_SCHEDULE = Duration.ofMinutes(5);
    static final Duration MAX_SCHEDULE = Duration.ofDays(60);

    private final ActivityAccess access;
    private final JdbcTemplate jdbc;
    private final Notifier notifier;
    private final RateLimiter limiter;
    private final Clock clock;
    private final int cardsPerDay;

    CardService(ActivityAccess access, JdbcTemplate jdbc, Notifier notifier, RateLimiter limiter, Clock clock,
            @Value("${wishmas.cards.per-day:20}") int cardsPerDay) {
        this.access = access;
        this.jdbc = jdbc;
        this.notifier = notifier;
        this.limiter = limiter;
        this.clock = clock;
        this.cardsPerDay = cardsPerDay;
    }

    @Transactional(readOnly = true)
    public CardSettings settings(UUID eventId, UUID userId) {
        Context ctx = access.context(eventId, userId);
        Settings s = access.settings(eventId, Activity.GREETING_CARDS);
        List<Template> templates = GameCatalog.CARD_TEMPLATES.stream().map(t -> new Template(t.key(), t.label())).toList();
        return new CardSettings(s.enabled(), s.enabled() && s.allowAnonymous(), s.enabled() && ctx.participant() && ctx.writable(), ctx.readOnlyReason(),
                templates);
    }

    /** People the caller can send a card to: the event's other approved participants. */
    @Transactional(readOnly = true)
    public List<Person> recipients(UUID eventId, UUID userId) {
        access.player(eventId, userId, Activity.GREETING_CARDS);
        return jdbc.query("""
                select u.id, %s as name, exists (select 1 from user_avatars a where a.user_id = u.id)
                from event_participants p join users u on u.id = p.user_id
                where p.event_id = ? and p.status = 'APPROVED' and p.user_id <> ? and u.status = 'ACTIVE'
                order by lower(%s)
                """.formatted(ActivityAccess.NAME, ActivityAccess.NAME), (rs, i) -> new Person(rs.getObject(1, UUID.class), rs.getString(2), rs.getBoolean(3)),
                eventId, userId);
    }

    @Transactional
    public SentCard send(UUID eventId, UUID userId, SendCard request) {
        Context ctx = access.player(eventId, userId, Activity.GREETING_CARDS);
        Settings s = access.settings(eventId, Activity.GREETING_CARDS);
        if (!GameCatalog.isCardTemplate(request.template())) {
            throw new FieldValidationException("template", "Choose one of the card designs");
        }
        boolean anonymous = Boolean.TRUE.equals(request.anonymous());
        if (anonymous && !s.allowAnonymous()) {
            throw new BusinessRuleException("Anonymous cards aren’t allowed in this event");
        }
        if (request.recipientUserId().equals(userId)) {
            throw new FieldValidationException("recipientUserId", "Choose someone other than yourself");
        }
        if (!isApprovedRecipient(eventId, request.recipientUserId())) {
            throw new FieldValidationException("recipientUserId", "Choose a confirmed participant of this event");
        }
        String message = request.message().strip();
        if (message.isEmpty()) {
            throw new FieldValidationException("message", "Write a message");
        }
        Instant now = Instant.now(clock);
        Instant deliverAt = request.deliverAt();
        if (deliverAt != null) {
            if (deliverAt.isBefore(now.plus(MIN_SCHEDULE))) {
                throw new FieldValidationException("deliverAt", "Schedule at least 5 minutes ahead, or send it now");
            }
            if (deliverAt.isAfter(now.plus(MAX_SCHEDULE))) {
                throw new FieldValidationException("deliverAt", "Schedule at most 60 days ahead");
            }
        }
        limiter.hit("cards:send", userId.toString(), cardsPerDay, Duration.ofDays(1));
        UUID id = UUID.randomUUID();
        boolean now_ = deliverAt == null;
        jdbc.update("""
                insert into greeting_cards (id, event_id, sender_user_id, recipient_user_id, template, message, anonymous, status, deliver_at, delivered_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, eventId, userId, request.recipientUserId(), request.template(), message, anonymous,
                now_ ? Status.DELIVERED.name() : Status.SCHEDULED.name(), ts(now_ ? now : deliverAt), now_ ? ts(now) : null);
        if (now_) {
            notifier.greetingCard(eventId, id, request.recipientUserId(), anonymous ? "Someone" : senderName(userId));
        }
        return sent(ctx, id);
    }

    @Transactional(readOnly = true)
    public List<ReceivedCard> received(UUID eventId, UUID userId) {
        Context ctx = access.viewer(eventId, userId, Activity.GREETING_CARDS);
        return jdbc.query("""
                select c.id, c.template, c.message, c.anonymous, c.sender_user_id, %s as name,
                       exists (select 1 from user_avatars a where a.user_id = c.sender_user_id), c.delivered_at, c.read_at is not null
                from greeting_cards c join users u on u.id = c.sender_user_id
                where c.event_id = ? and c.recipient_user_id = ? and c.status = 'DELIVERED' and not c.recipient_removed
                order by c.delivered_at desc limit 200
                """.formatted(ActivityAccess.NAME), (rs, i) -> {
            boolean anonymous = rs.getBoolean(4);
            Person from = anonymous ? null : new Person(rs.getObject(5, UUID.class), rs.getString(6), rs.getBoolean(7));
            return new ReceivedCard(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), anonymous, from, instant(rs, 8), rs.getBoolean(9));
        }, ctx.eventId(), userId);
    }

    @Transactional(readOnly = true)
    public List<SentCard> sent(UUID eventId, UUID userId) {
        Context ctx = access.viewer(eventId, userId, Activity.GREETING_CARDS);
        return jdbc.query(SENT_SELECT + " where c.event_id = ? and c.sender_user_id = ? order by c.created_at desc limit 200", CardService::sentRow,
                ctx.eventId(), userId);
    }

    @Transactional
    public void markRead(UUID eventId, UUID cardId, UUID userId) {
        access.viewer(eventId, userId, Activity.GREETING_CARDS);
        if (jdbc.update("""
                update greeting_cards set read_at = coalesce(read_at, now())
                where id = ? and event_id = ? and recipient_user_id = ? and status = 'DELIVERED' and not recipient_removed
                """, cardId, eventId, userId) == 0) {
            throw new ResourceNotFoundException("Card");
        }
    }

    /** The sender cancels a card that hasn't been delivered; the recipient removes one from their cards. */
    @Transactional
    public void remove(UUID eventId, UUID cardId, UUID userId) {
        access.context(eventId, userId);
        int recipient = jdbc.update("""
                update greeting_cards set recipient_removed = true
                where id = ? and event_id = ? and recipient_user_id = ? and status = 'DELIVERED'
                """, cardId, eventId, userId);
        if (recipient > 0) {
            return;
        }
        Status status = jdbc.query("select status from greeting_cards where id = ? and event_id = ? and sender_user_id = ? for update",
                (rs, i) -> Status.valueOf(rs.getString(1)), cardId, eventId, userId).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Card"));
        if (status != Status.SCHEDULED) {
            throw new ConflictException(status == Status.DELIVERED ? "This card was already delivered" : "This card was already cancelled");
        }
        jdbc.update("update greeting_cards set status = 'CANCELLED' where id = ?", cardId);
    }

    // ------------------------------------------------------------------ helpers

    private static final String SENT_SELECT = """
            select c.id, c.recipient_user_id, %s as name, exists (select 1 from user_avatars a where a.user_id = c.recipient_user_id),
                   c.template, c.message, c.anonymous, c.status, c.deliver_at, c.delivered_at, c.created_at
            from greeting_cards c join users u on u.id = c.recipient_user_id
            """.formatted(ActivityAccess.NAME);

    private SentCard sent(Context ctx, UUID id) {
        return jdbc.query(SENT_SELECT + " where c.id = ?", CardService::sentRow, id).stream().findFirst().orElseThrow();
    }

    private static SentCard sentRow(ResultSet rs, int i) throws SQLException {
        return new SentCard(rs.getObject(1, UUID.class), new Person(rs.getObject(2, UUID.class), rs.getString(3), rs.getBoolean(4)), rs.getString(5),
                rs.getString(6), rs.getBoolean(7), Status.valueOf(rs.getString(8)), instant(rs, 9), instant(rs, 10), instant(rs, 11));
    }

    boolean isApprovedRecipient(UUID eventId, UUID userId) {
        return !jdbc.queryForList("""
                select 1 from event_participants p join users u on u.id = p.user_id
                where p.event_id = ? and p.user_id = ? and p.status = 'APPROVED' and u.status = 'ACTIVE'
                """, eventId, userId).isEmpty();
    }

    String senderName(UUID userId) {
        return jdbc.queryForObject("select " + ActivityAccess.NAME + " from users u where u.id = ?", String.class, userId);
    }

    static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, int column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}

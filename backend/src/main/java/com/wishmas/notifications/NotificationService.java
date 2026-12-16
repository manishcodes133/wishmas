package com.wishmas.notifications;

import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.notifications.NotificationDtos.CategoryPreference;
import com.wishmas.notifications.NotificationDtos.CategoryUpdate;
import com.wishmas.notifications.NotificationDtos.NotificationView;
import com.wishmas.notifications.NotificationDtos.Preferences;
import com.wishmas.notifications.NotificationDtos.PreferencesUpdate;
import com.wishmas.notifications.NotificationDtos.ReminderFrequency;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The single entry point for creating notifications. {@link #send} writes the notification and its
 * delivery rows inside the caller's transaction (transactional outbox): they exist exactly when the
 * business change that caused them commits. E-mail is delivered later by {@link EmailDeliveryWorker};
 * the in-app copy is pushed over STOMP after commit. Nothing here sends mail directly.
 */
@Service
public class NotificationService {

    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    NotificationService(JdbcTemplate jdbc, ApplicationEventPublisher publisher, Clock clock) {
        this.jdbc = jdbc;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** Effective settings of one user for one notification. */
    record Channels(boolean inApp, boolean email) {
        boolean any() {
            return inApp || email;
        }
    }

    // ------------------------------------------------------------------ creating

    /** Stores one notification (idempotent per dedupe key). Returns false if preferences suppressed it or it already existed. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean send(NotificationRequest request) {
        Channels channels = channels(request.userId(), request.type(), request.reminderFinal());
        if (!channels.any()) {
            return false;
        }
        Instant now = Instant.now(clock);
        String title = clip(request.title(), 200);
        String body = clip(request.body() == null ? "" : request.body(), 2000);
        String link = request.link() != null && request.link().startsWith("/") && !request.link().startsWith("//") ? clip(request.link(), 500) : null;

        if (request.collapseKey() != null) {
            List<UUID> existing = jdbc.query(
                    "select id from notifications where user_id = ? and collapse_key = ? and read_at is null for update",
                    (rs, i) -> rs.getObject(1, UUID.class), request.userId(), request.collapseKey());
            if (!existing.isEmpty()) {
                // Refresh the unread one; no second e-mail while the first is unread.
                jdbc.update("update notifications set title = ?, body = ?, link = ?, created_at = ?, in_app = ? where id = ?",
                        title, body, link, Timestamp.from(now), channels.inApp(), existing.getFirst());
                if (channels.inApp()) {
                    publisher.publishEvent(new NotificationPushListener.Created(request.userId(), find(existing.getFirst())));
                }
                return false;
            }
        }

        UUID id = UUID.randomUUID();
        int inserted = jdbc.update("""
                insert into notifications (id, user_id, type, category, title, body, link, event_id, in_app, dedupe_key, collapse_key, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) on conflict (user_id, dedupe_key) do nothing
                """, id, request.userId(), request.type().name(), request.type().category().name(), title, body, link, request.eventId(),
                channels.inApp(), request.dedupeKey(), request.collapseKey(), Timestamp.from(now));
        if (inserted == 0) {
            return false;
        }
        jdbc.update("insert into notification_deliveries (id, notification_id, channel, status, sent_at) values (?, ?, 'IN_APP', ?, ?)",
                UUID.randomUUID(), id, channels.inApp() ? "SENT" : "SKIPPED", channels.inApp() ? Timestamp.from(now) : null);
        if (request.type().email()) {
            jdbc.update("insert into notification_deliveries (id, notification_id, channel, status, next_attempt_at) values (?, ?, 'EMAIL', ?, ?)",
                    UUID.randomUUID(), id, channels.email() ? "PENDING" : "SKIPPED", Timestamp.from(now));
        }
        if (channels.inApp()) {
            publisher.publishEvent(new NotificationPushListener.Created(request.userId(), find(id)));
        }
        return true;
    }

    /** Effective channels after global, category and reminder-frequency preferences. */
    Channels channels(UUID userId, NotificationType type, Boolean reminderFinal) {
        NotificationCategory category = type.category();
        if (category.mandatory()) {
            return new Channels(true, type.email());
        }
        List<Object[]> global = jdbc.query("select email_enabled, in_app_enabled, reminder_frequency from notification_preferences where user_id = ?",
                (rs, i) -> new Object[] {rs.getBoolean(1), rs.getBoolean(2), rs.getString(3)}, userId);
        boolean email = global.isEmpty() || (Boolean) global.getFirst()[0];
        boolean inApp = global.isEmpty() || (Boolean) global.getFirst()[1];
        ReminderFrequency frequency = global.isEmpty() ? ReminderFrequency.NORMAL : ReminderFrequency.valueOf((String) global.getFirst()[2]);
        if (reminderFinal != null && (frequency == ReminderFrequency.OFF || (frequency == ReminderFrequency.MINIMAL && !reminderFinal))) {
            return new Channels(false, false);
        }
        List<boolean[]> perCategory = jdbc.query(
                "select email_enabled, in_app_enabled from notification_category_preferences where user_id = ? and category = ?",
                (rs, i) -> new boolean[] {rs.getBoolean(1), rs.getBoolean(2)}, userId, category.name());
        if (!perCategory.isEmpty()) {
            email &= perCategory.getFirst()[0];
            inApp &= perCategory.getFirst()[1];
        }
        return new Channels(inApp, email && type.email());
    }

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public PageResponse<NotificationView> list(UUID userId, boolean unreadOnly, int page, int size) {
        int limit = Math.min(50, Math.max(1, size));
        int offset = Math.max(0, page) * limit;
        String filter = unreadOnly ? " and read_at is null" : "";
        List<NotificationView> items = jdbc.query(
                "select id, type, category, title, body, link, event_id, read_at, created_at from notifications where user_id = ? and in_app"
                        + filter + " order by created_at desc, id desc limit ? offset ?",
                (rs, i) -> view(rs), userId, limit, offset);
        Long total = jdbc.queryForObject("select count(*) from notifications where user_id = ? and in_app" + filter, Long.class, userId);
        return PageResponse.from(new PageImpl<>(items, PageRequest.of(Math.max(0, page), limit), total == null ? 0 : total), v -> v);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        Long count = jdbc.queryForObject("select count(*) from notifications where user_id = ? and in_app and read_at is null", Long.class, userId);
        return count == null ? 0 : count;
    }

    @Transactional
    public NotificationView markRead(UUID userId, UUID notificationId) {
        jdbc.update("update notifications set read_at = ? where id = ? and user_id = ? and read_at is null", Timestamp.from(Instant.now(clock)), notificationId, userId);
        NotificationView view = find(notificationId);
        if (view == null || !belongsTo(notificationId, userId)) {
            throw new ResourceNotFoundException("Notification");
        }
        return view;
    }

    @Transactional
    public int markAllRead(UUID userId) {
        return jdbc.update("update notifications set read_at = ? where user_id = ? and in_app and read_at is null", Timestamp.from(Instant.now(clock)), userId);
    }

    private boolean belongsTo(UUID notificationId, UUID userId) {
        Integer n = jdbc.queryForObject("select count(*) from notifications where id = ? and user_id = ? and in_app", Integer.class, notificationId, userId);
        return n != null && n > 0;
    }

    NotificationView find(UUID id) {
        return jdbc.query("select id, type, category, title, body, link, event_id, read_at, created_at from notifications where id = ?", (rs, i) -> view(rs), id)
                .stream().findFirst().orElse(null);
    }

    private static NotificationView view(ResultSet rs) throws SQLException {
        return new NotificationView(
                rs.getObject(1, UUID.class),
                NotificationType.valueOf(rs.getString(2)),
                NotificationCategory.valueOf(rs.getString(3)),
                rs.getString(4),
                rs.getString(5),
                rs.getString(6),
                rs.getObject(7, UUID.class),
                rs.getTimestamp(8) != null,
                rs.getTimestamp(9).toInstant());
    }

    // ------------------------------------------------------------------ preferences

    @Transactional(readOnly = true)
    public Preferences preferences(UUID userId) {
        Optional<Object[]> global = jdbc.query("select email_enabled, in_app_enabled, reminder_frequency from notification_preferences where user_id = ?",
                (rs, i) -> new Object[] {rs.getBoolean(1), rs.getBoolean(2), rs.getString(3)}, userId).stream().findFirst();
        Map<NotificationCategory, boolean[]> overrides = new EnumMap<>(NotificationCategory.class);
        jdbc.query("select category, email_enabled, in_app_enabled from notification_category_preferences where user_id = ?",
                rs -> {
                    overrides.put(NotificationCategory.valueOf(rs.getString(1)), new boolean[] {rs.getBoolean(2), rs.getBoolean(3)});
                }, userId);
        List<CategoryPreference> categories = new ArrayList<>();
        for (NotificationCategory c : NotificationCategory.values()) {
            boolean[] o = overrides.get(c);
            categories.add(new CategoryPreference(c, c.label(), c.mandatory() || o == null || o[0], c.mandatory() || o == null || o[1], c.mandatory()));
        }
        return new Preferences(
                global.map(g -> (Boolean) g[0]).orElse(true),
                global.map(g -> (Boolean) g[1]).orElse(true),
                global.map(g -> ReminderFrequency.valueOf((String) g[2])).orElse(ReminderFrequency.NORMAL),
                categories);
    }

    @Transactional
    public Preferences updatePreferences(UUID userId, PreferencesUpdate update) {
        jdbc.update("""
                insert into notification_preferences (user_id, email_enabled, in_app_enabled, reminder_frequency) values (?, ?, ?, ?)
                on conflict (user_id) do update set email_enabled = excluded.email_enabled, in_app_enabled = excluded.in_app_enabled,
                    reminder_frequency = excluded.reminder_frequency
                """, userId, update.emailEnabled(), update.inAppEnabled(), update.reminderFrequency().name());
        for (CategoryUpdate c : update.categories()) {
            if (c.category().mandatory()) {
                continue; // cannot be switched off
            }
            jdbc.update("""
                    insert into notification_category_preferences (user_id, category, email_enabled, in_app_enabled) values (?, ?, ?, ?)
                    on conflict (user_id, category) do update set email_enabled = excluded.email_enabled, in_app_enabled = excluded.in_app_enabled
                    """, userId, c.category().name(), c.email(), c.inApp());
        }
        return preferences(userId);
    }

    static String clip(String value, int max) {
        String cleaned = value.replaceAll("[\\p{Cc}&&[^\\n]]", " ").strip();
        return cleaned.length() <= max ? cleaned : cleaned.substring(0, max - 1) + "…";
    }
}

package com.wishmas.notifications;

import com.wishmas.config.AuthProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Delivers pending e-mail notifications from the outbox.
 *
 * <ul>
 *   <li>Claim: one UPDATE … WHERE id IN (SELECT … FOR UPDATE SKIP LOCKED) moves due rows to SENDING
 *       with a lease. Several instances never claim the same row; a row whose worker died is reclaimed
 *       after the lease.
 *   <li>Re-check at send time: the account must be active with a verified e-mail and the user's
 *       current preferences must still allow it; otherwise the row is SKIPPED or CANCELLED.
 *   <li>Retry: failures back off (1 min, 5 min, 30 min, 2 h) up to {@code max-attempts}, then FAILED.
 *       Only the exception type is stored and logged, never addresses or content.
 * </ul>
 * A crash between the SMTP hand-off and the status update can, at worst, send one e-mail twice;
 * that is the usual at-least-once trade-off of an outbox.
 */
@Component
class EmailDeliveryWorker {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryWorker.class);
    private static final Duration LEASE = Duration.ofMinutes(5);
    private static final Duration[] BACKOFF = {Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2)};

    private record Claimed(UUID deliveryId, UUID notificationId, int attempts) {}

    private record Content(UUID userId, NotificationType type, String title, String body, String link, String email, String userStatus,
                           boolean verified, String name, String eventName) {}

    private final JdbcTemplate jdbc;
    private final JavaMailSender mailSender;
    private final AuthProperties auth;
    private final NotificationService notifications;
    private final Clock clock;
    private final boolean enabled;
    private final int batchSize;
    private final int maxAttempts;

    EmailDeliveryWorker(
            JdbcTemplate jdbc,
            JavaMailSender mailSender,
            AuthProperties auth,
            NotificationService notifications,
            Clock clock,
            @Value("${wishmas.notifications.jobs-enabled:true}") boolean enabled,
            @Value("${wishmas.notifications.email-batch-size:20}") int batchSize,
            @Value("${wishmas.notifications.max-attempts:5}") int maxAttempts) {
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.auth = auth;
        this.notifications = notifications;
        this.clock = clock;
        this.enabled = enabled;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${wishmas.notifications.email-interval:15s}", initialDelayString = "${wishmas.notifications.initial-delay:30s}")
    void tick() {
        if (!enabled) {
            return;
        }
        try {
            int processed;
            do {
                processed = runOnce();
            } while (processed == batchSize);
        } catch (RuntimeException ex) {
            log.error("E-mail delivery run failed ({})", ex.getClass().getSimpleName(), ex);
        }
    }

    int runOnce() {
        Instant now = Instant.now(clock);
        List<Claimed> claimed = jdbc.query("""
                update notification_deliveries d set status = 'SENDING', locked_until = ?, attempts = d.attempts + 1
                where d.id in (
                    select id from notification_deliveries
                    where channel = 'EMAIL'
                      and ((status = 'PENDING' and next_attempt_at <= ?) or (status = 'SENDING' and locked_until < ?))
                    order by next_attempt_at
                    limit ?
                    for update skip locked)
                returning d.id, d.notification_id, d.attempts
                """, (rs, i) -> new Claimed(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getInt(3)),
                Timestamp.from(now.plus(LEASE)), Timestamp.from(now), Timestamp.from(now), batchSize);
        for (Claimed c : claimed) {
            deliver(c);
        }
        return claimed.size();
    }

    private void deliver(Claimed claimed) {
        Content content = jdbc.query("""
                select n.user_id, n.type, n.title, n.body, n.link, u.email, u.status, u.email_verified_at is not null,
                       coalesce(nullif(btrim(u.display_name), ''), u.full_name), e.name
                from notifications n join users u on u.id = n.user_id left join events e on e.id = n.event_id
                where n.id = ?
                """, (rs, i) -> new Content(rs.getObject(1, UUID.class), NotificationType.valueOf(rs.getString(2)), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getString(7), rs.getBoolean(8), rs.getString(9), rs.getString(10)), claimed.notificationId())
                .stream().findFirst().orElse(null);
        if (content == null) {
            finish(claimed, "CANCELLED", "notification missing");
            return;
        }
        if (!"ACTIVE".equals(content.userStatus())) {
            finish(claimed, "SKIPPED", "account not active");
            return;
        }
        if (!content.verified()) {
            finish(claimed, "SKIPPED", "e-mail not verified");
            return;
        }
        if (!notifications.channels(content.userId(), content.type(), null).email()) {
            finish(claimed, "CANCELLED", "disabled in preferences");
            return;
        }
        try {
            send(content);
            jdbc.update("update notification_deliveries set status = 'SENT', sent_at = ?, locked_until = null, last_error = null where id = ?",
                    Timestamp.from(Instant.now(clock)), claimed.deliveryId());
        } catch (RuntimeException ex) {
            String error = ex.getClass().getSimpleName();
            if (claimed.attempts() >= maxAttempts) {
                finish(claimed, "FAILED", error);
                log.warn("Notification e-mail {} failed permanently after {} attempts ({})", claimed.deliveryId(), claimed.attempts(), error);
            } else {
                Duration wait = BACKOFF[Math.min(claimed.attempts() - 1, BACKOFF.length - 1)];
                jdbc.update("update notification_deliveries set status = 'PENDING', next_attempt_at = ?, locked_until = null, last_error = ? where id = ?",
                        Timestamp.from(Instant.now(clock).plus(wait)), error, claimed.deliveryId());
                log.warn("Notification e-mail {} failed (attempt {}, {}); retrying in {}", claimed.deliveryId(), claimed.attempts(), error, wait);
            }
        }
    }

    private void finish(Claimed claimed, String status, String reason) {
        jdbc.update("update notification_deliveries set status = ?, locked_until = null, last_error = ? where id = ?", status, reason, claimed.deliveryId());
    }

    private void send(Content c) {
        String base = auth.frontendBaseUrl().replaceAll("/+$", "");
        String action = c.link() == null ? null : base + c.link();
        NotificationEmailTemplate.Rendered mail = NotificationEmailTemplate.render(c.name(), c.title(), c.body(), c.eventName(), action, base + "/app/notifications/settings");
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(auth.mailFrom());
            helper.setTo(c.email());
            helper.setSubject(mail.subject());
            helper.setText(mail.text(), mail.html());
            mailSender.send(mime);
        } catch (MessagingException ex) {
            throw new MailPreparationException(ex);
        }
    }
}

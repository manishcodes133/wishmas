package com.wishmas.notifications;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Data retention for notifications (daily, 04:15 server time). Deletes, in batches of 1,000 so no
 * transaction or lock is held for long:
 *
 * <ul>
 *   <li>in-app notifications that were read more than {@code retention-days} ago;
 *   <li>e-mail-only notifications older than {@code retention-days} whose delivery is finished
 *       (never one still PENDING or SENDING).
 * </ul>
 *
 * Unread in-app notifications are never deleted. Deliveries go with their notification (cascade).
 * Idempotent, so several instances running it at once is harmless. {@code retention-days <= 0}
 * disables it. The audit log is not touched: it is append-only and kept.
 */
@Component
class NotificationRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationRetentionJob.class);
    private static final int BATCH = 1_000;
    private static final int MAX_BATCHES = 200;

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final int retentionDays;

    NotificationRetentionJob(JdbcTemplate jdbc, Clock clock, @Value("${wishmas.retention.notification-days:180}") int retentionDays) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "${wishmas.retention.cron:0 15 4 * * *}")
    void purge() {
        if (retentionDays <= 0) {
            return;
        }
        Timestamp cutoff = Timestamp.from(Instant.now(clock).minus(Duration.ofDays(retentionDays)));
        int read = deleteInBatches("""
                delete from notifications where id in (
                    select id from notifications where in_app and read_at is not null and read_at < ? limit ?)
                """, cutoff);
        int emailOnly = deleteInBatches("""
                delete from notifications where id in (
                    select n.id from notifications n
                    where not n.in_app and n.created_at < ?
                      and not exists (select 1 from notification_deliveries d
                                      where d.notification_id = n.id and d.status in ('PENDING', 'SENDING'))
                    limit ?)
                """, cutoff);
        if (read + emailOnly > 0) {
            log.info("Notification retention removed {} read and {} e-mail-only notifications older than {} days", read, emailOnly, retentionDays);
        }
    }

    private int deleteInBatches(String sql, Timestamp cutoff) {
        int total = 0;
        for (int i = 0; i < MAX_BATCHES; i++) {
            int n = jdbc.update(sql, cutoff, BATCH);
            total += n;
            if (n < BATCH) {
                break;
            }
        }
        return total;
    }
}

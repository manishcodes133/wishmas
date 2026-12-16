package com.wishmas.notifications;

import java.util.UUID;

/**
 * One notification for one user.
 *
 * @param link         app-relative path ("/app/events/…"), or null
 * @param dedupeKey    stored once per user: a retry or duplicate trigger creates nothing new
 * @param collapseKey  while an unread notification with this key exists it is refreshed instead
 * @param reminderFinal null for non-reminders; for reminders, whether this is the last occurrence
 *                     (users with reminder frequency MINIMAL only get the last one)
 */
public record NotificationRequest(
        UUID userId,
        NotificationType type,
        String title,
        String body,
        String link,
        UUID eventId,
        String dedupeKey,
        String collapseKey,
        Boolean reminderFinal) {

    public static NotificationRequest of(UUID userId, NotificationType type, String title, String body, String link, UUID eventId, String dedupeKey) {
        return new NotificationRequest(userId, type, title, body, link, eventId, dedupeKey, null, null);
    }
}

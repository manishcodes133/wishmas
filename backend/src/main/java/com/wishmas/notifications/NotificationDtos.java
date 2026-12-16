package com.wishmas.notifications;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NotificationDtos {

    private NotificationDtos() {}

    public enum ReminderFrequency { NORMAL, MINIMAL, OFF }

    public record NotificationView(
            UUID id, NotificationType type, NotificationCategory category, String title, String body, String link, UUID eventId, boolean read, Instant createdAt) {}

    public record UnreadCount(long count) {}

    public record CategoryPreference(NotificationCategory category, String label, boolean email, boolean inApp, boolean mandatory) {}

    public record Preferences(boolean emailEnabled, boolean inAppEnabled, ReminderFrequency reminderFrequency, List<CategoryPreference> categories) {}

    public record CategoryUpdate(@NotNull NotificationCategory category, boolean email, boolean inApp) {}

    public record PreferencesUpdate(
            @NotNull Boolean emailEnabled,
            @NotNull Boolean inAppEnabled,
            @NotNull ReminderFrequency reminderFrequency,
            @NotNull List<@Valid CategoryUpdate> categories) {}

    /** Pushed to {@code /user/queue/notifications}. */
    public record Push(String type, NotificationView notification) {}
}

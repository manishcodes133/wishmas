package com.wishmas.users;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** The account as shown to its owner. Contains no password hash, token or other secret. */
@Schema(name = "UserProfile")
public record UserProfileResponse(
        UUID id,
        String email,
        String fullName,
        @Schema(description = "Optional preferred name; null when not set") String displayName,
        @Schema(description = "displayName when set, otherwise fullName") String effectiveName,
        boolean emailVerified,
        PlatformRole role,
        @Schema(description = "Fetch the picture from GET /api/v1/users/me/avatar when true") boolean hasAvatar,
        @Schema(description = "Changes whenever the picture changes; use for cache busting") Long avatarVersion,
        Preferences preferences,
        Instant createdAt) {

    @Schema(name = "UserPreferences")
    public record Preferences(String timeZone, boolean emailNotifications, boolean reminderEmails) {}

    public static UserProfileResponse from(User user, Instant avatarUpdatedAt) {
        String displayName = user.getDisplayName();
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                displayName,
                displayName != null ? displayName : user.getFullName(),
                user.isEmailVerified(),
                user.getPlatformRole(),
                avatarUpdatedAt != null,
                avatarUpdatedAt != null ? avatarUpdatedAt.toEpochMilli() : null,
                new Preferences(user.getTimeZone(), user.isEmailNotifications(), user.isReminderEmails()),
                user.getCreatedAt());
    }
}

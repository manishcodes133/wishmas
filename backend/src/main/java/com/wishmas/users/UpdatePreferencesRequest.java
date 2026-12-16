package com.wishmas.users;

import com.wishmas.common.validation.ValidTimeZone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Replaces all account preferences. */
public record UpdatePreferencesRequest(
        @NotBlank @ValidTimeZone String timeZone,
        @NotNull Boolean emailNotifications,
        @NotNull Boolean reminderEmails) {}

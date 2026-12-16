package com.wishmas.users;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** The complete profile, as shown to its owner only. Contains no password hash, token or other secret. */
@Schema(name = "Profile")
public record ProfileResponse(
        UUID userId,
        String firstName,
        String lastName,
        String fullName,
        @Schema(description = "Optional preferred name; null when not set") String displayName,
        @Schema(description = "displayName when set, otherwise fullName") String effectiveName,
        String username,
        @Schema(description = "Read-only here: changing an e-mail address needs a verified workflow") String email,
        boolean emailVerified,
        String phoneNumber,
        String bio,
        String timeZone,
        String preferredLanguage,
        boolean hasAvatar,
        Long avatarVersion,
        Instant createdAt,
        Instant updatedAt) {}

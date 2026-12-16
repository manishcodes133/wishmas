package com.wishmas.auth;

import com.wishmas.users.UserProfileResponse;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Returned by login and refresh. The access token is for the {@code Authorization: Bearer} header
 * and must be kept in memory only. The refresh token is NOT in this body: it travels exclusively in
 * an HttpOnly cookie.
 */
@Schema(name = "AuthResponse")
public record AuthResponse(
        String accessToken,
        String tokenType,
        @Schema(description = "Seconds until the access token expires") long expiresIn,
        UserProfileResponse user) {

    public static AuthResponse bearer(String accessToken, long expiresIn, UserProfileResponse user) {
        return new AuthResponse(accessToken, "Bearer", expiresIn, user);
    }

    @Override
    public String toString() {
        return "AuthResponse[user=" + user.id() + "]";
    }
}

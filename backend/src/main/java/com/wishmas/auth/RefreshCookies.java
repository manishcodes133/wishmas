package com.wishmas.auth;

import com.wishmas.config.AuthProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * Builds the refresh-token cookie: {@code HttpOnly} (scripts cannot read it), {@code SameSite=Strict},
 * {@code Secure} outside local development, and scoped to {@code /api/v1/auth} so it is never sent
 * with ordinary API calls.
 */
@Component
public class RefreshCookies {

    static final String PATH = "/api/v1/auth";

    private final AuthProperties properties;
    private final Clock clock;

    RefreshCookies(AuthProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public String issue(String rawToken, Instant expiresAt) {
        Duration maxAge = Duration.between(Instant.now(clock), expiresAt);
        return build(rawToken, maxAge.isNegative() ? Duration.ZERO : maxAge).toString();
    }

    public String clear() {
        return build("", Duration.ZERO).toString();
    }

    public Optional<String> read(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, properties.refreshCookieName());
        return cookie == null || cookie.getValue().isBlank() ? Optional.empty() : Optional.of(cookie.getValue());
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(properties.refreshCookieName(), value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}

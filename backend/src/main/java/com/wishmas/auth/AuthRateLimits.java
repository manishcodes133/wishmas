package com.wishmas.auth;

import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.config.AuthProperties;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The rate-limit policy for every sensitive auth endpoint (docs/SECURITY_REQUIREMENTS.md §3.5). */
@Component
class AuthRateLimits {

    private final RateLimiter limiter;
    private final AuthProperties.RateLimit limits;

    AuthRateLimits(RateLimiter limiter, AuthProperties properties) {
        this.limiter = limiter;
        this.limits = properties.rateLimit();
    }

    void login(String normalizedEmail, String ip) {
        limiter.hit("login:email", normalizedEmail, limits.loginPerEmail(), limits.loginWindow());
        limiter.hit("login:ip", ip, limits.loginPerIp(), limits.loginWindow());
    }

    /** Sign in with Google: the address is only known after verification, so limit per IP. */
    void googleLogin(String ip) {
        limiter.hit("google-login:ip", ip, limits.loginPerIp(), limits.loginWindow());
    }

    /** Register, resend-verification and forgot-password each get their own budget per address and IP. */
    void sensitive(String action, String normalizedEmail, String ip) {
        limiter.hit(action + ":email", normalizedEmail, limits.sensitivePerEmail(), limits.sensitiveWindow());
        limiter.hit(action + ":ip", ip, limits.sensitivePerIp(), limits.sensitiveWindow());
    }

    void refresh(String rawRefreshToken) {
        limiter.hit("refresh:token", rawRefreshToken, limits.refreshPerToken(), limits.refreshWindow());
    }

    void changePassword(UUID userId) {
        limiter.hit("change-password:user", userId.toString(), limits.loginPerEmail(), limits.loginWindow());
    }
}

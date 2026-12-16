package com.wishmas.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Authentication settings bound from {@code wishmas.auth.*}. The JWT signing secret has no default
 * anywhere: it must come from the environment ({@code JWT_SECRET}) so no key is ever committed.
 */
@Validated
@ConfigurationProperties(prefix = "wishmas.auth")
public record AuthProperties(
        @NotBlank String jwtSecret,
        @DefaultValue("wishmas") @NotBlank String issuer,
        @DefaultValue("15m") @NotNull Duration accessTokenTtl,
        @DefaultValue("7d") @NotNull Duration refreshTokenTtl,
        @DefaultValue("30d") @NotNull Duration refreshTokenAbsoluteTtl,
        @DefaultValue("10s") @NotNull Duration refreshReuseGrace,
        @DefaultValue("24h") @NotNull Duration verificationTokenTtl,
        @DefaultValue("1h") @NotNull Duration resetTokenTtl,
        @DefaultValue("wishmas_refresh") @NotBlank String refreshCookieName,
        @DefaultValue("false") boolean cookieSecure,
        @DefaultValue("http://localhost:5173") @NotBlank String frontendBaseUrl,
        @DefaultValue("no-reply@wishmas.local") @NotBlank String mailFrom,
        @DefaultValue("true") boolean mailAsync,
        @DefaultValue("2026-12") @NotBlank String termsVersion,
        @Valid @DefaultValue RateLimit rateLimit) {

    /** Minimum HS256 key size (RFC 7518 §3.2). */
    private static final int MIN_SECRET_BYTES = 32;

    public AuthProperties {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(jwtSecret == null ? "" : jwtSecret.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "wishmas.auth.jwt-secret (JWT_SECRET) must be standard Base64. "
                            + "Generate one with: openssl rand -base64 48");
        }
        if (key.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "wishmas.auth.jwt-secret (JWT_SECRET) must decode to at least 32 bytes. "
                            + "Generate one with: openssl rand -base64 48");
        }
    }

    public byte[] jwtSecretBytes() {
        return Base64.getDecoder().decode(jwtSecret.trim());
    }

    /** Fixed-window limits (see docs/SECURITY_REQUIREMENTS.md §3.5). */
    public record RateLimit(
            @DefaultValue("5") @Min(1) int loginPerEmail,
            @DefaultValue("20") @Min(1) int loginPerIp,
            @DefaultValue("1m") @NotNull Duration loginWindow,
            @DefaultValue("3") @Min(1) int sensitivePerEmail,
            @DefaultValue("20") @Min(1) int sensitivePerIp,
            @DefaultValue("15m") @NotNull Duration sensitiveWindow,
            @DefaultValue("30") @Min(1) int refreshPerToken,
            @DefaultValue("1m") @NotNull Duration refreshWindow) {}
}

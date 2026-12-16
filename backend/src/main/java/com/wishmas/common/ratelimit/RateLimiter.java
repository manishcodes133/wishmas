package com.wishmas.common.ratelimit;

import com.wishmas.common.exception.RateLimitExceededException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis-backed fixed-window rate limiter for sensitive endpoints.
 *
 * <p>Identifiers (e-mail addresses, tokens, IPs) are hashed before they become Redis keys so
 * personal data and secrets never sit in Redis in clear text.
 *
 * <p>Availability over strictness: if Redis is unreachable the request is allowed and a warning
 * is logged (an outage of the limiter must not lock every user out of the application).
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
    private static final String PREFIX = "wishmas:rl:";

    private final StringRedisTemplate redis;

    public RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * Counts one hit for {@code scope}/{@code identifier} and throws when more than {@code max}
     * hits happened inside the current window.
     */
    public void hit(String scope, String identifier, int max, Duration window) {
        String key = PREFIX + scope + ":" + digest(identifier);
        try {
            Long count = redis.opsForValue().increment(key);
            if (count == null) {
                return;
            }
            if (count == 1L) {
                redis.expire(key, window);
            }
            if (count > max) {
                Long ttl = redis.getExpire(key);
                if (ttl == null || ttl < 0) {
                    // Self-heal a key that lost its TTL (crash between INCR and EXPIRE).
                    redis.expire(key, window);
                    ttl = window.toSeconds();
                }
                throw new RateLimitExceededException(ttl);
            }
        } catch (RateLimitExceededException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("Rate limiter unavailable for scope {}: {}", scope, ex.getClass().getSimpleName());
        }
    }

    static String digest(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 16);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

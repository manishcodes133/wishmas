package com.wishmas.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Deletes long-expired verification, reset and refresh tokens so the tables stay small. */
@Component
class AuthCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(AuthCleanupJob.class);

    private final AuthTokenRepository authTokens;
    private final RefreshTokenRepository refreshTokens;
    private final Clock clock;

    AuthCleanupJob(AuthTokenRepository authTokens, RefreshTokenRepository refreshTokens, Clock clock) {
        this.authTokens = authTokens;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeExpired() {
        Instant cutoff = Instant.now(clock).minus(Duration.ofDays(1));
        int emailTokens = authTokens.deleteExpiredBefore(cutoff);
        int sessions = refreshTokens.deleteExpiredBefore(cutoff);
        log.info("Auth cleanup removed {} email tokens and {} refresh tokens", emailTokens, sessions);
    }
}

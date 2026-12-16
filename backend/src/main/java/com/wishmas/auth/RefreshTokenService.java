package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.config.AuthProperties;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh-token lifecycle: issue, rotate on every use, detect reuse, revoke.
 *
 * <p>Each login starts a family. Using a refresh token marks it rotated and returns a successor in
 * the same family. If an already-rotated token is presented again it was either stolen or replayed:
 * outside a short grace period (concurrent tabs legitimately race) the entire family is revoked.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    /** A newly issued refresh token and the session it belongs to. The raw value is shown once. */
    public record IssuedRefreshToken(String rawToken, UUID familyId, Instant expiresAt, User user) {
        @Override
        public String toString() {
            return "IssuedRefreshToken[family=" + familyId + "]";
        }
    }

    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final AuthProperties properties;
    private final Clock clock;

    public RefreshTokenService(
            RefreshTokenRepository tokens, UserRepository users, AuthProperties properties, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
    }

    /** Starts a new session (family) for a freshly authenticated user. */
    @Transactional
    public IssuedRefreshToken startSession(User user) {
        Instant now = Instant.now(clock);
        return issue(user, UUID.randomUUID(), now.plus(properties.refreshTokenAbsoluteTtl()), now);
    }

    /**
     * Exchanges a refresh token for its successor. Failures revoke what must be revoked and still
     * commit ({@code noRollbackFor}), then surface as a generic 401.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public IssuedRefreshToken rotate(String rawToken) {
        Instant now = Instant.now(clock);
        RefreshToken current = tokens.findByTokenHash(TokenGenerator.hash(rawToken)).orElseThrow(this::sessionExpired);

        if (current.getRevokedAt() != null) {
            throw sessionExpired();
        }
        if (current.getRotatedAt() != null) {
            Duration sinceRotation = Duration.between(current.getRotatedAt(), now);
            if (sinceRotation.compareTo(properties.refreshReuseGrace()) > 0) {
                tokens.revokeFamily(current.getFamilyId(), now);
                log.warn("Refresh token reuse detected; revoked session family {}", current.getFamilyId());
            }
            // Within the grace period this is almost certainly a concurrent request from the same
            // browser: reject it without punishing the session.
            throw sessionExpired();
        }
        if (!current.getExpiresAt().isAfter(now) || !current.getFamilyExpiresAt().isAfter(now)) {
            throw sessionExpired();
        }
        User user = users.findById(current.getUserId()).orElseThrow(this::sessionExpired);
        if (!user.isActive()) {
            tokens.revokeFamily(current.getFamilyId(), now);
            throw sessionExpired();
        }
        if (tokens.markRotated(current.getId(), now) != 1) {
            throw sessionExpired(); // lost a race with a concurrent rotation
        }
        return issue(user, current.getFamilyId(), current.getFamilyExpiresAt(), now);
    }

    /** Revokes the session a refresh token belongs to. Unknown or already revoked tokens are ignored. */
    @Transactional
    public void revokeSession(String rawToken) {
        tokens.findByTokenHash(TokenGenerator.hash(rawToken))
                .ifPresent(token -> tokens.revokeFamily(token.getFamilyId(), Instant.now(clock)));
    }

    @Transactional
    public void revokeAllSessions(UUID userId) {
        tokens.revokeAllForUser(userId, Instant.now(clock));
    }

    @Transactional
    public void revokeOtherSessions(UUID userId, UUID keepFamilyId) {
        tokens.revokeAllForUserExceptFamily(userId, keepFamilyId, Instant.now(clock));
    }

    private IssuedRefreshToken issue(User user, UUID familyId, Instant familyExpiresAt, Instant now) {
        String raw = TokenGenerator.newToken();
        Instant expiresAt = now.plus(properties.refreshTokenTtl());
        if (expiresAt.isAfter(familyExpiresAt)) {
            expiresAt = familyExpiresAt;
        }
        tokens.save(new RefreshToken(user.getId(), familyId, TokenGenerator.hash(raw), expiresAt, familyExpiresAt));
        return new IssuedRefreshToken(raw, familyId, expiresAt, user);
    }

    private ApiException sessionExpired() {
        return new ApiException(ErrorCode.UNAUTHENTICATED, "Your session has expired. Please sign in again.");
    }
}

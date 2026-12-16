package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Creates and redeems single-use e-mail tokens (verification, password reset). */
@Service
class AuthTokenService {

    private final AuthTokenRepository tokens;
    private final Clock clock;

    AuthTokenService(AuthTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    // Methods that throw ApiException (a normal outcome for a bad token) declare noRollbackFor: they
    // join their caller's transaction, and an exception crossing this proxy would otherwise mark that
    // transaction rollback-only and turn a clean 400 into a 500.

    /** Issues a new token and invalidates any older unused token of the same type for the user. */
    @Transactional(propagation = Propagation.MANDATORY)
    String issue(UUID userId, AuthTokenType type, Duration ttl) {
        Instant now = Instant.now(clock);
        tokens.consumeAll(userId, type, now);
        String raw = TokenGenerator.newToken();
        tokens.save(new AuthToken(userId, type, TokenGenerator.hash(raw), now.plus(ttl)));
        return raw;
    }

    /** Returns the token if it exists, is unused and unexpired; otherwise throws a safe 400. */
    @Transactional(readOnly = true, noRollbackFor = ApiException.class)
    AuthToken requireUsable(String raw, AuthTokenType type) {
        AuthToken token = tokens.findByTokenHashAndType(TokenGenerator.hash(raw), type).orElseThrow(AuthTokenService::invalid);
        if (token.isConsumed()) {
            throw invalid();
        }
        if (token.isExpiredAt(Instant.now(clock))) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "This link has expired. Request a new one.");
        }
        return token;
    }

    /** Marks the token used; exactly one of any concurrent callers succeeds. */
    @Transactional(propagation = Propagation.MANDATORY, noRollbackFor = ApiException.class)
    void consume(AuthToken token) {
        if (tokens.consume(token.getId(), Instant.now(clock)) != 1) {
            throw invalid();
        }
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.INVALID_TOKEN, "This link is invalid or has already been used.");
    }
}

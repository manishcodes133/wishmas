package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.config.AuthProperties;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationService {

    private final UserRepository users;
    private final AuthTokenService tokens;
    private final ApplicationEventPublisher events;
    private final AuthProperties properties;
    private final Clock clock;

    EmailVerificationService(
            UserRepository users,
            AuthTokenService tokens,
            ApplicationEventPublisher events,
            AuthProperties properties,
            Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    /** Creates a fresh verification token (replacing older ones) and queues the e-mail. */
    @Transactional
    void issueFor(User user) {
        String raw = tokens.issue(user.getId(), AuthTokenType.VERIFY_EMAIL, properties.verificationTokenTtl());
        events.publishEvent(new AuthEmailEvent(AuthEmailEvent.Kind.VERIFY_EMAIL, user.getEmail(), user.getFullName(), raw));
    }

    /** Sends a new link if the address belongs to an active, unverified account. Never reveals which. */
    @Transactional
    public void resend(String email) {
        users.findByEmail(EmailAddresses.normalize(email))
                .filter(user -> user.isActive() && !user.isEmailVerified())
                .ifPresent(this::issueFor);
    }

    /** Consumes the token and verifies the address. A token works exactly once. */
    @Transactional(noRollbackFor = ApiException.class)
    public void verify(String rawToken) {
        AuthToken token = tokens.requireUsable(rawToken, AuthTokenType.VERIFY_EMAIL);
        User user = users.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_TOKEN, "This link is invalid or has already been used."));
        tokens.consume(token);
        user.markEmailVerified(Instant.now(clock));
    }
}

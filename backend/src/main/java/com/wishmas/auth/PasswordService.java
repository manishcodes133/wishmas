package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.config.AuthProperties;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Password recovery (forgot / validate / reset) and password change for signed-in users. */
@Service
public class PasswordService {

    private final UserRepository users;
    private final AuthTokenService tokens;
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final AuthProperties properties;

    PasswordService(
            UserRepository users,
            AuthTokenService tokens,
            RefreshTokenService refreshTokens,
            PasswordEncoder passwordEncoder,
            ApplicationEventPublisher events,
            AuthProperties properties) {
        this.users = users;
        this.tokens = tokens;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
        this.properties = properties;
    }

    /** Starts recovery. Behaves identically for unknown, disabled and valid addresses. */
    @Transactional
    public void forgotPassword(String email) {
        users.findByEmail(EmailAddresses.normalize(email)).filter(User::isActive).ifPresent(user -> {
            String raw = tokens.issue(user.getId(), AuthTokenType.RESET_PASSWORD, properties.resetTokenTtl());
            events.publishEvent(
                    new AuthEmailEvent(AuthEmailEvent.Kind.RESET_PASSWORD, user.getEmail(), user.getFullName(), raw));
        });
    }

    /** Lets the reset page tell the user immediately whether the link is still good. Does not consume it. */
    @Transactional(readOnly = true, noRollbackFor = ApiException.class)
    public void validateResetToken(String rawToken) {
        tokens.requireUsable(rawToken, AuthTokenType.RESET_PASSWORD);
    }

    /** Sets a new password with a single-use token and signs the account out everywhere. */
    @Transactional(noRollbackFor = ApiException.class)
    public void resetPassword(String rawToken, String newPassword) {
        AuthToken token = tokens.requireUsable(rawToken, AuthTokenType.RESET_PASSWORD);
        User user = users.findById(token.getUserId())
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_TOKEN, "This link is invalid or has already been used."));
        tokens.consume(token);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokens.revokeAllSessions(user.getId());
    }

    /** Changes the password of the signed-in user and ends every other session. */
    @Transactional
    public void changePassword(UUID userId, UUID currentSessionId, String currentPassword, String newPassword) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Authentication is required"));
        if (!matches(currentPassword, user.getPasswordHash())) {
            throw new FieldValidationException("currentPassword", "Current password is incorrect");
        }
        if (currentPassword.equals(newPassword)) {
            throw new FieldValidationException("password", "Choose a password different from your current one");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokens.revokeOtherSessions(userId, currentSessionId);
    }

    private boolean matches(String raw, String hash) {
        return raw.getBytes(StandardCharsets.UTF_8).length <= 72 && passwordEncoder.matches(raw, hash);
    }
}

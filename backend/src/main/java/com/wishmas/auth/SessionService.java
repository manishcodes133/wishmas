package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserStatus;
import com.wishmas.users.UserProfileResponse;
import com.wishmas.users.UserRepository;
import com.wishmas.users.UserService;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Login, token renewal and logout. */
@Service
public class SessionService {

    /** The response body plus the refresh token that must go into the cookie (never into the body). */
    public record SessionResult(AuthResponse body, RefreshTokenService.IssuedRefreshToken refreshToken) {}

    private final UserRepository users;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokens;
    private final RefreshTokenService refreshTokens;
    /** Verified against when the e-mail is unknown, so unknown and wrong-password take equally long. */
    private final String timingEqualizerHash;

    SessionService(
            UserRepository users,
            UserService userService,
            PasswordEncoder passwordEncoder,
            AccessTokenService accessTokens,
            RefreshTokenService refreshTokens) {
        this.users = users;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.timingEqualizerHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    public SessionResult login(LoginRequest request) {
        User user = users.findByEmail(EmailAddresses.normalize(request.email())).orElse(null);
        boolean passwordOk = verify(request.password(), user != null ? user.getPasswordHash() : timingEqualizerHash);
        if (user != null && passwordOk && user.getStatus() == UserStatus.SUSPENDED) {
            // Only told after the correct password, so it reveals nothing to someone guessing.
            throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED, "This account is suspended. Contact Wishmas support.");
        }
        if (user == null || !passwordOk || !user.isActive()) {
            // One message for unknown e-mail, wrong password and disabled account.
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Invalid email or password");
        }
        return result(refreshTokens.startSession(user));
    }

    /**
     * Starts a session for an account already authenticated another way (Sign in with Google).
     * Applies the same account-status rules as {@link #login}.
     */
    public SessionResult startSession(User user) {
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED, "This account is suspended. Contact Wishmas support.");
        }
        if (!user.isActive()) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "This account cannot sign in");
        }
        return result(refreshTokens.startSession(user));
    }

    public SessionResult refresh(String rawRefreshToken) {
        return result(refreshTokens.rotate(rawRefreshToken));
    }

    public void logout(String rawRefreshToken) {
        refreshTokens.revokeSession(rawRefreshToken);
    }

    private SessionResult result(RefreshTokenService.IssuedRefreshToken issued) {
        AccessTokenService.IssuedAccessToken access = accessTokens.issue(issued.user(), issued.familyId());
        UserProfileResponse profile = userService.getProfile(issued.user().getId());
        return new SessionResult(AuthResponse.bearer(access.token(), access.expiresInSeconds(), profile), issued);
    }

    private boolean verify(String rawPassword, String hash) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            passwordEncoder.matches("x", hash); // keep timing uniform
            return false;
        }
        return passwordEncoder.matches(rawPassword, hash);
    }
}

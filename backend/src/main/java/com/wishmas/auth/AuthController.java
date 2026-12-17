package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.UserProfileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication API. Public endpoints validate their own inputs and are rate limited; the refresh
 * token only ever travels in an HttpOnly cookie, never in a body.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, verification, login, token renewal and recovery")
public class AuthController {

    private static final MessageResponse EMAIL_SENT =
            new MessageResponse("If that address is eligible, an email with instructions is on its way.");

    private final RegistrationService registration;
    private final EmailVerificationService verification;
    private final SessionService sessions;
    private final PasswordService passwords;
    private final AuthRateLimits rateLimits;
    private final CookieRequestGuard cookieGuard;
    private final RefreshCookies cookies;
    private final GoogleIdTokenVerifier googleVerifier;
    private final GoogleSignInService googleSignIn;

    AuthController(
            RegistrationService registration,
            EmailVerificationService verification,
            SessionService sessions,
            PasswordService passwords,
            AuthRateLimits rateLimits,
            CookieRequestGuard cookieGuard,
            RefreshCookies cookies,
            GoogleIdTokenVerifier googleVerifier,
            GoogleSignInService googleSignIn) {
        this.registration = registration;
        this.verification = verification;
        this.sessions = sessions;
        this.passwords = passwords;
        this.rateLimits = rateLimits;
        this.cookieGuard = cookieGuard;
        this.cookies = cookies;
        this.googleVerifier = googleVerifier;
        this.googleSignIn = googleSignIn;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account and send the verification email")
    public UserProfileResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        rateLimits.sensitive("register", EmailAddresses.normalize(request.email()), http.getRemoteAddr());
        return registration.register(request);
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify an email address with the token from the verification email")
    public MessageResponse verifyEmail(@Valid @RequestBody TokenRequest request) {
        verification.verify(request.token());
        return new MessageResponse("Your email address is verified.");
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Send a new verification email (generic response)")
    public MessageResponse resendVerification(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        String email = EmailAddresses.normalize(request.email());
        rateLimits.sensitive("resend-verification", email, http.getRemoteAddr());
        verification.resend(email);
        return EMAIL_SENT;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Sign in with email and password",
            description = "Returns a short-lived access token in the body and sets the refresh token as an HttpOnly cookie.")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        rateLimits.login(EmailAddresses.normalize(request.email()), http.getRemoteAddr());
        return withSession(sessions.login(request));
    }

    @PostMapping("/google")
    @Operation(
            summary = "Sign in (or sign up) with a Google ID token",
            description = "Verifies the Google credential, creates a verified account on first use, and starts a session "
                    + "exactly like /login. Returns 404 when Sign in with Google is not configured.")
    public ResponseEntity<AuthResponse> google(@Valid @RequestBody GoogleLoginRequest request, HttpServletRequest http) {
        rateLimits.googleLogin(http.getRemoteAddr());
        GoogleIdTokenVerifier.GoogleIdentity identity = googleVerifier.verify(request.credential());
        return withSession(googleSignIn.signIn(identity));
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Renew the access token using the refresh cookie",
            description = "Rotates the refresh token. Requires the X-Wishmas-Client header (CSRF protection).")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest http) {
        cookieGuard.verify(http);
        String token = cookies.read(http)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "You are not signed in"));
        rateLimits.refresh(token);
        return withSession(sessions.refresh(token));
    }

    @PostMapping("/logout")
    @Operation(
            summary = "Sign out: revokes the refresh session and clears the cookie",
            description = "Idempotent. Requires the X-Wishmas-Client header (CSRF protection).")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        cookieGuard.verify(http);
        cookies.read(http).ifPresent(sessions::logout);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request a password reset email (generic response)")
    public MessageResponse forgotPassword(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        String email = EmailAddresses.normalize(request.email());
        rateLimits.sensitive("forgot-password", email, http.getRemoteAddr());
        passwords.forgotPassword(email);
        return EMAIL_SENT;
    }

    @PostMapping("/reset-password/validate")
    @Operation(summary = "Check that a reset link is still usable (does not consume it)")
    public MessageResponse validateResetToken(@Valid @RequestBody TokenRequest request) {
        passwords.validateResetToken(request.token());
        return new MessageResponse("The link is valid.");
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password using a single-use reset token")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwords.resetPassword(request.token(), request.password());
        return new MessageResponse("Your password has been changed. Sign in with your new password.");
    }

    @PostMapping("/change-password")
    @Operation(
            summary = "Change my password; ends all my other sessions",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME))
    public MessageResponse changePassword(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        rateLimits.changePassword(CurrentUser.id(jwt));
        passwords.changePassword(
                CurrentUser.id(jwt), CurrentUser.sessionId(jwt), request.currentPassword(), request.password());
        return new MessageResponse("Your password has been changed.");
    }

    private ResponseEntity<AuthResponse> withSession(SessionService.SessionResult result) {
        RefreshTokenService.IssuedRefreshToken refresh = result.refreshToken();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.issue(refresh.rawToken(), refresh.expiresAt()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(result.body());
    }
}

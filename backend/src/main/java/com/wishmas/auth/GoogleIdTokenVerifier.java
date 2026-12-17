package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.config.GoogleAuthProperties;
import java.util.List;
import java.util.Set;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Verifies the ID token ("credential") that Google Identity Services hands to the browser: signature
 * against Google's published keys, issuer, audience (our client ID), expiry, and a verified e-mail.
 */
@Component
public class GoogleIdTokenVerifier {

    /** What Wishmas needs from a verified Google account. */
    public record GoogleIdentity(String subject, String email, String name) {
        @Override
        public String toString() {
            return "GoogleIdentity[redacted]";
        }
    }

    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final GoogleAuthProperties properties;
    private volatile JwtDecoder decoder;

    GoogleIdTokenVerifier(GoogleAuthProperties properties) {
        this.properties = properties;
    }

    public boolean enabled() {
        return properties.enabled();
    }

    public GoogleIdentity verify(String credential) {
        if (!enabled()) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Sign in with Google is not available");
        }
        Jwt jwt;
        try {
            jwt = decoder().decode(credential);
        } catch (JwtException ex) {
            throw invalid();
        }
        Object verified = jwt.getClaims().get("email_verified");
        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank() || !(Boolean.TRUE.equals(verified) || "true".equals(verified))) {
            throw new ApiException(
                    ErrorCode.INVALID_CREDENTIALS, "Your Google account has no verified email address");
        }
        return new GoogleIdentity(jwt.getSubject(), email, jwt.getClaimAsString("name"));
    }

    private JwtDecoder decoder() {
        JwtDecoder current = decoder;
        if (current == null) {
            synchronized (this) {
                if (decoder == null) {
                    NimbusJwtDecoder built = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
                    built.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                            new JwtTimestampValidator(), issuerValidator(), audienceValidator(properties.clientId())));
                    decoder = built;
                }
                current = decoder;
            }
        }
        return current;
    }

    private static OAuth2TokenValidator<Jwt> issuerValidator() {
        return jwt -> jwt.getIssuer() != null && ISSUERS.contains(jwt.getIssuer().toString())
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Wrong issuer", null));
    }

    private static OAuth2TokenValidator<Jwt> audienceValidator(String clientId) {
        return jwt -> {
            List<String> audience = jwt.getAudience();
            return audience != null && audience.contains(clientId.trim())
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Wrong audience", null));
        };
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, "Google sign-in failed. Please try again.");
    }
}

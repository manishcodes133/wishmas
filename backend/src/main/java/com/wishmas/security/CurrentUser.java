package com.wishmas.security;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the authenticated user from a validated access token. */
public final class CurrentUser {

    /** Claim carrying the refresh-token family (session) the access token belongs to. */
    public static final String SESSION_CLAIM = "sid";
    public static final String ROLES_CLAIM = "roles";

    private CurrentUser() {}

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    public static UUID sessionId(Jwt jwt) {
        return UUID.fromString(jwt.getClaimAsString(SESSION_CLAIM));
    }
}

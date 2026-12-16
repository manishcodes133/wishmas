package com.wishmas.common.web;

import java.util.regex.Pattern;

/** Keeps secrets that travel in URL paths out of logs. */
public final class LogSafe {

    /** Invitation tokens are the path segment right after /invitations/ (organization-scoped paths use ids, not tokens). */
    private static final Pattern INVITATION_TOKEN = Pattern.compile("(/api/v1/invitations/)[^/?#]+");

    private LogSafe() {}

    public static String path(String requestUri) {
        return requestUri == null ? null : INVITATION_TOKEN.matcher(requestUri).replaceAll("$1{token}");
    }
}

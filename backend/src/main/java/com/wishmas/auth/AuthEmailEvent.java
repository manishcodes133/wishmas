package com.wishmas.auth;

/**
 * Request to send a security e-mail. Carries the raw token, which exists nowhere else, so
 * {@code toString} deliberately prints neither the token nor the address.
 */
public record AuthEmailEvent(Kind kind, String toEmail, String toName, String rawToken) {

    public enum Kind {
        VERIFY_EMAIL,
        RESET_PASSWORD
    }

    @Override
    public String toString() {
        return "AuthEmailEvent[kind=" + kind + "]";
    }
}

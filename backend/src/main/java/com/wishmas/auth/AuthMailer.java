package com.wishmas.auth;

/** Delivers authentication e-mails. Implementations must never log the link or token. */
public interface AuthMailer {

    void sendVerificationEmail(String toEmail, String toName, String verificationUrl);

    void sendPasswordResetEmail(String toEmail, String toName, String resetUrl);
}

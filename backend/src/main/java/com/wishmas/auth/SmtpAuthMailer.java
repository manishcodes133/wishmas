package com.wishmas.auth;

import com.wishmas.config.AuthProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** SMTP delivery through Spring Mail (Mailpit in development, a real relay in production). */
@Component
class SmtpAuthMailer implements AuthMailer {

    private final JavaMailSender mailSender;
    private final AuthProperties properties;

    SmtpAuthMailer(JavaMailSender mailSender, AuthProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void sendVerificationEmail(String toEmail, String toName, String verificationUrl) {
        send(
                toEmail,
                "Confirm your Wishmas email address",
                "Hi " + safeName(toName) + ",\n\n"
                        + "Welcome to Wishmas. Confirm your email address to start joining events:\n\n"
                        + verificationUrl + "\n\n"
                        + "This link can be used once and expires in "
                        + hours(properties.verificationTokenTtl().toHours()) + ".\n"
                        + "If you did not create a Wishmas account, you can ignore this email.\n");
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String toName, String resetUrl) {
        send(
                toEmail,
                "Reset your Wishmas password",
                "Hi " + safeName(toName) + ",\n\n"
                        + "We received a request to reset your Wishmas password. Choose a new one here:\n\n"
                        + resetUrl + "\n\n"
                        + "This link can be used once and expires in "
                        + hours(properties.resetTokenTtl().toHours()) + ".\n"
                        + "If you did not ask for this, ignore this email: your password has not changed.\n");
    }

    private void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }

    private static String hours(long hours) {
        return hours <= 1 ? "1 hour" : hours + " hours";
    }

    /** Names are user input: drop control characters so they cannot inject lines into the mail. */
    private static String safeName(String name) {
        String cleaned = name == null ? "" : name.replaceAll("\\p{Cntrl}", " ").trim();
        return cleaned.isEmpty() ? "there" : cleaned;
    }
}

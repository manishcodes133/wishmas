package com.wishmas.auth;

import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Test double: records outgoing security e-mails so tests can use the (otherwise unobservable) raw tokens. */
public class CapturingAuthMailer implements AuthMailer {

    public record Mail(String kind, String to, String name, String url) {

        /** The raw token from the link's {@code token} query parameter. */
        public String token() {
            String query = URI.create(url).getRawQuery();
            return query.substring(query.indexOf("token=") + "token=".length());
        }
    }

    private final List<Mail> sent = new CopyOnWriteArrayList<>();

    @Override
    public void sendVerificationEmail(String toEmail, String toName, String verificationUrl) {
        sent.add(new Mail("VERIFY", toEmail, toName, verificationUrl));
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String toName, String resetUrl) {
        sent.add(new Mail("RESET", toEmail, toName, resetUrl));
    }

    public List<Mail> to(String email, String kind) {
        return sent.stream().filter(m -> m.to().equals(email) && m.kind().equals(kind)).toList();
    }

    public Mail last(String email, String kind) {
        List<Mail> mails = to(email, kind);
        if (mails.isEmpty()) {
            throw new AssertionError("No " + kind + " email was sent to " + email);
        }
        return mails.get(mails.size() - 1);
    }
}

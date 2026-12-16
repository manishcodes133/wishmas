package com.wishmas.invitations;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/** Test double: records invitation e-mails (the only place the raw token is observable) and can be told to fail. */
public class CapturingInvitationMailer implements InvitationMailer {

    private final List<InvitationMessage> sent = new CopyOnWriteArrayList<>();
    private final AtomicBoolean failing = new AtomicBoolean();

    @Override
    public void send(InvitationMessage message) {
        if (failing.get()) {
            throw new IllegalStateException("simulated SMTP outage");
        }
        sent.add(message);
    }

    public void setFailing(boolean failing) {
        this.failing.set(failing);
    }

    public List<InvitationMessage> to(String email) {
        return sent.stream().filter(m -> m.toEmail().equals(email)).toList();
    }

    public InvitationMessage last(String email) {
        List<InvitationMessage> mails = to(email);
        if (mails.isEmpty()) {
            throw new AssertionError("No invitation e-mail was sent to " + email);
        }
        return mails.get(mails.size() - 1);
    }

    public int count() {
        return sent.size();
    }

    /** The raw token from the link's last path segment. */
    public static String tokenOf(InvitationMessage message) {
        String link = message.link();
        return link.substring(link.lastIndexOf('/') + 1);
    }
}

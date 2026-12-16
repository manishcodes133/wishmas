package com.wishmas.invitations;

/** Delivers invitation e-mails. Implementations must never log the link or token; a failure must throw. */
public interface InvitationMailer {

    void send(InvitationMessage message);
}

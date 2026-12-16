package com.wishmas.invitations;

/** What happened to the e-mail for the invitation's current token. NOT_SENT = link-only invitation. */
public enum DeliveryStatus {
    NOT_SENT,
    QUEUED,
    SENT,
    FAILED
}

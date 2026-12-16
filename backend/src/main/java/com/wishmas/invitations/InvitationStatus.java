package com.wishmas.invitations;

/** Lifecycle of an invitation. EXPIRED is also derived on read for pending rows past their expiry. */
public enum InvitationStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED,
    REVOKED
}

package com.wishmas.participants;

public enum ParticipantStatus {
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    WITHDRAWN,
    REMOVED;

    /** Holds (or is waiting for) a place in the event. */
    public boolean isActive() {
        return this == PENDING_APPROVAL || this == APPROVED;
    }
}

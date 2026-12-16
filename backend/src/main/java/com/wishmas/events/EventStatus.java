package com.wishmas.events;

import java.util.List;

/**
 * Lifecycle of an event. The allowed moves between these states live in {@link EventLifecycle};
 * nothing else may change an event's status.
 */
public enum EventStatus {
    DRAFT,
    UPCOMING,
    REGISTRATION_OPEN,
    REGISTRATION_CLOSED,
    MATCHING,
    ACTIVE,
    REVEAL_PENDING,
    COMPLETED,
    CANCELLED;

    /** The normal path, in order (CANCELLED is a side exit). */
    static final List<EventStatus> PATH =
            List.of(DRAFT, UPCOMING, REGISTRATION_OPEN, REGISTRATION_CLOSED, MATCHING, ACTIVE, REVEAL_PENDING, COMPLETED);

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }

    /** True once the event has been published (anything but a draft). */
    public boolean isPublished() {
        return this != DRAFT;
    }

    /** True from the moment matching starts: the participant list and the rules are then fixed. */
    public boolean isMatchingOrLater() {
        return this == MATCHING || this == ACTIVE || this == REVEAL_PENDING || this == COMPLETED;
    }

    public String label() {
        return name().toLowerCase().replace('_', ' ');
    }
}

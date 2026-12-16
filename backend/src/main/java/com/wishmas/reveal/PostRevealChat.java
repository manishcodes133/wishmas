package com.wishmas.reveal;

/** What the anonymous chat does once the event has been revealed. */
public enum PostRevealChat {
    /** The conversation stays visible but no new messages can be sent (the default). */
    READ_ONLY,
    /** Chat continues; the Santa keeps their festive persona. */
    ANONYMOUS,
    /** Chat continues; the recipient now sees their Santa's real name. */
    IDENTIFIED
}

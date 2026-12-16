package com.wishmas.events;

/** Validation patterns shared by event requests (same rules as organization input). */
final class EventInput {

    /** Single-line text without control characters or angle brackets. */
    static final String TEXT = "^[^\\p{Cntrl}<>]*$";

    /** Like {@link #TEXT} but allows line breaks. */
    static final String MULTILINE = "^[^<>\\p{Cntrl}]*(?:[\\r\\n]+[^<>\\p{Cntrl}]*)*$";

    /** https only, no credentials, no whitespace or markup characters. Empty means "not set". */
    static final String HTTPS_URL = "^$|^https://[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?(?::[0-9]{1,5})?(?:[/?#][^\\s<>\"'\\\\@]*)?$";

    private EventInput() {}
}

package com.wishmas.participants;

/** How a participant got into the event. */
public enum ParticipantSource {
    /** An organization member signed up from the event page. */
    SELF,
    /** An organization member used the event's shareable join link. */
    LINK,
    /** An organizer added the member directly. */
    ORGANIZER
}

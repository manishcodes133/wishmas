package com.wishmas.events;

/** What the caller may do with the event right now, computed by the server. The UI only uses it to show controls. */
public record EventPermissions(
        boolean isOrganizer,
        boolean canEdit,
        boolean canPublish,
        boolean canOpenRegistration,
        boolean canCloseRegistration,
        boolean canCancel) {}

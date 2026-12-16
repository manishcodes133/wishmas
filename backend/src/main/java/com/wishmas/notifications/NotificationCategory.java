package com.wishmas.notifications;

/** What a notification is about; users switch categories on or off per channel. */
public enum NotificationCategory {
    ACCOUNT("Account and security", true),
    INVITATIONS("Invitations", false),
    REGISTRATION("Event registration", false),
    REMINDERS("Reminders", false),
    MATCHING("Secret Santa assignments", false),
    CHAT("Anonymous chat messages", false),
    GIFTS("Gifts", false),
    ANNOUNCEMENTS("Announcements and Christmas Wall", false),
    EVENT_UPDATES("Event updates (cancellation, reveal, completion)", false),
    ACTIVITIES("Games and greeting cards", false);

    private final String label;
    private final boolean mandatory;

    NotificationCategory(String label, boolean mandatory) {
        this.label = label;
        this.mandatory = mandatory;
    }

    public String label() {
        return label;
    }

    /** Mandatory categories cannot be switched off (security and account notices). */
    public boolean mandatory() {
        return mandatory;
    }
}

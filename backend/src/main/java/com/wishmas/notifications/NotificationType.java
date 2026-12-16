package com.wishmas.notifications;

/** Every kind of notification, its category and whether it is e-mailed (subject to preferences). */
public enum NotificationType {
    ORGANIZATION_INVITATION(NotificationCategory.INVITATIONS, false), // the invitations module sends its own e-mail
    EVENT_INVITATION(NotificationCategory.INVITATIONS, true),
    REGISTRATION_CONFIRMED(NotificationCategory.REGISTRATION, true),
    REGISTRATION_RECEIVED(NotificationCategory.REGISTRATION, false),
    REGISTRATION_REQUEST(NotificationCategory.REGISTRATION, false),
    REGISTRATION_APPROVED(NotificationCategory.REGISTRATION, true),
    REGISTRATION_REJECTED(NotificationCategory.REGISTRATION, true),
    PARTICIPATION_REMOVED(NotificationCategory.REGISTRATION, true),
    REGISTRATION_CLOSING(NotificationCategory.REMINDERS, true),
    WISHLIST_REMINDER(NotificationCategory.REMINDERS, true),
    MATCHING_COMPLETED(NotificationCategory.MATCHING, true),
    ASSIGNMENT_CHANGED(NotificationCategory.MATCHING, true),
    CHAT_MESSAGE(NotificationCategory.CHAT, true),
    GIFT_DEADLINE(NotificationCategory.REMINDERS, true),
    GIFT_EXCHANGE(NotificationCategory.REMINDERS, true),
    ANNOUNCEMENT(NotificationCategory.ANNOUNCEMENTS, true),
    WALL_COMMENT(NotificationCategory.ANNOUNCEMENTS, false),
    WALL_REPORT(NotificationCategory.ANNOUNCEMENTS, false),
    GREETING_CARD(NotificationCategory.ACTIVITIES, true),
    FINAL_REVEAL(NotificationCategory.EVENT_UPDATES, true),
    EVENT_COMPLETED(NotificationCategory.EVENT_UPDATES, true),
    EVENT_CANCELLED(NotificationCategory.EVENT_UPDATES, true);

    private final NotificationCategory category;
    private final boolean email;

    NotificationType(NotificationCategory category, boolean email) {
        this.category = category;
        this.email = email;
    }

    public NotificationCategory category() {
        return category;
    }

    public boolean email() {
        return email;
    }
}

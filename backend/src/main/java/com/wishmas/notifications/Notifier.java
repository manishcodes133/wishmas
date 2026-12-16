package com.wishmas.notifications;

import com.wishmas.invitations.InvitationMessage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns domain happenings into notifications (wording, links, recipients). Callers invoke it inside
 * their own transaction, so notifications commit or roll back with the change. Texts never reveal a
 * Secret Santa's identity or any assignment to anyone but the person concerned.
 */
@Component
public class Notifier {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm (zzz)", Locale.ENGLISH);

    public enum ParticipantChange { JOINED, REQUESTED, ADDED, APPROVED, REJECTED, REMOVED }

    record EventInfo(UUID id, String name, ZoneId zone, UUID organizationId) {

        String format(Instant at) {
            return WHEN.format(at.atZone(zone));
        }

        String path(String suffix) {
            return "/app/events/" + id + (suffix == null || suffix.isEmpty() ? "" : "/" + suffix);
        }
    }

    private final NotificationService notifications;
    private final JdbcTemplate jdbc;

    Notifier(NotificationService notifications, JdbcTemplate jdbc) {
        this.notifications = notifications;
        this.jdbc = jdbc;
    }

    Optional<EventInfo> event(UUID eventId) {
        return jdbc.query("select id, name, time_zone, organization_id from events where id = ?",
                (rs, i) -> new EventInfo(rs.getObject(1, UUID.class), rs.getString(2), zone(rs.getString(3)), rs.getObject(4, UUID.class)), eventId)
                .stream().findFirst();
    }

    private static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (RuntimeException ex) {
            return ZoneId.of("UTC");
        }
    }

    // ------------------------------------------------------------------ registration

    @Transactional(propagation = Propagation.MANDATORY)
    public void participantChanged(UUID eventId, UUID userId, ParticipantChange change, String reason) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        String why = reason == null || reason.isBlank() ? "" : " Reason: " + reason.trim();
        switch (change) {
            case JOINED -> notifications.send(NotificationRequest.of(userId, NotificationType.REGISTRATION_CONFIRMED,
                    "You're in: " + e.name(), "Your registration for " + e.name() + " is confirmed. Next: fill in your wishlist.", e.path(""), eventId, null));
            case ADDED -> notifications.send(NotificationRequest.of(userId, NotificationType.REGISTRATION_CONFIRMED,
                    "You were added to " + e.name(), "An organizer added you to " + e.name() + ". Next: fill in your wishlist.", e.path(""), eventId, null));
            case REQUESTED -> {
                notifications.send(NotificationRequest.of(userId, NotificationType.REGISTRATION_RECEIVED,
                        "Registration received: " + e.name(), "An organizer will review your registration for " + e.name() + ".", e.path(""), eventId, null));
                for (UUID organizer : organizers(e.organizationId())) {
                    notifications.send(new NotificationRequest(organizer, NotificationType.REGISTRATION_REQUEST,
                            "Registrations waiting for approval", "Someone asked to join " + e.name() + ".", e.path("participants"), eventId, null,
                            "approval:" + eventId, null));
                }
            }
            case APPROVED -> notifications.send(NotificationRequest.of(userId, NotificationType.REGISTRATION_APPROVED,
                    "Approved: " + e.name(), "Your registration for " + e.name() + " was approved. Next: fill in your wishlist.", e.path(""), eventId, null));
            case REJECTED -> notifications.send(NotificationRequest.of(userId, NotificationType.REGISTRATION_REJECTED,
                    "Registration not approved: " + e.name(), "Your registration for " + e.name() + " was not approved." + why, e.path(""), eventId, null));
            case REMOVED -> notifications.send(NotificationRequest.of(userId, NotificationType.PARTICIPATION_REMOVED,
                    "Removed from " + e.name(), "An organizer removed you from " + e.name() + "." + why, e.path(""), eventId, null));
        }
    }

    // ------------------------------------------------------------------ matching

    /** Tells every matched giver that their assignment is ready (or changed). Never says who. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void matchingCompleted(UUID eventId, UUID runId, boolean rematch) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        List<UUID> givers = jdbc.query("select giver_user_id from matching_assignments where run_id = ? and active",
                (rs, i) -> rs.getObject(1, UUID.class), runId);
        for (UUID giver : givers) {
            notifications.send(rematch
                    ? NotificationRequest.of(giver, NotificationType.ASSIGNMENT_CHANGED, "Your Secret Santa assignment changed",
                            "The organizers redid the matching for " + e.name() + ". Open Wishmas to see whom you're giving to now.", e.path("my-santa"), eventId,
                            "matching:" + runId)
                    : NotificationRequest.of(giver, NotificationType.MATCHING_COMPLETED, "Your Secret Santa assignment is ready",
                            "The matching for " + e.name() + " is done. Open Wishmas to find out whom you're giving to.", e.path("my-santa"), eventId,
                            "matching:" + runId));
        }
    }

    // ------------------------------------------------------------------ chat

    /**
     * A new chat message. Collapsed per conversation while unread, so a burst of messages makes one
     * notification and at most one e-mail. The message text is never included.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void chatMessage(UUID eventId, UUID conversationId, UUID toUserId, boolean fromSanta, String senderLabel) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        String title = fromSanta ? "New message from your Secret Santa" : "New message from " + senderLabel;
        String body = (fromSanta ? senderLabel + " (your Secret Santa)" : senderLabel + ", whom you're giving to,") + " sent you a message in " + e.name() + ".";
        notifications.send(new NotificationRequest(toUserId, NotificationType.CHAT_MESSAGE, title, body, e.path("chat") + "?c=" + conversationId, eventId,
                null, "chat:" + conversationId, null));
    }

    // ------------------------------------------------------------------ lifecycle

    @Transactional(propagation = Propagation.MANDATORY)
    public void eventCancelled(UUID eventId, String reason) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        String why = reason == null || reason.isBlank() ? "" : " Reason: " + reason.trim();
        for (UUID user : participants(eventId, true)) {
            notifications.send(NotificationRequest.of(user, NotificationType.EVENT_CANCELLED, e.name() + " was cancelled",
                    "The organizers cancelled " + e.name() + "." + why, e.path(""), eventId, "cancelled:" + eventId));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void eventCompleted(UUID eventId) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        for (UUID user : participants(eventId, false)) {
            notifications.send(NotificationRequest.of(user, NotificationType.EVENT_COMPLETED, e.name() + " is complete",
                    "Thanks for taking part in " + e.name() + "! Merry Christmas.", e.path(""), eventId, "completed:" + eventId));
        }
    }

    /** The reveal (Phase 15): tells every confirmed participant that their Secret Santa is revealed. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void finalReveal(UUID eventId) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        for (UUID user : participants(eventId, false)) {
            notifications.send(NotificationRequest.of(user, NotificationType.FINAL_REVEAL, "The big reveal: " + e.name(),
                    "Find out who your Secret Santa was in " + e.name() + ".", e.path("reveal"), eventId, "reveal:" + eventId));
        }
    }

    /** A new announcement: one notification per approved participant and organizer, except its author. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void announcement(UUID eventId, UUID announcementId, UUID authorId, String title, String preview) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        java.util.Set<UUID> recipients = new java.util.LinkedHashSet<>(participants(eventId, false));
        recipients.addAll(organizers(e.organizationId()));
        recipients.remove(authorId);
        for (UUID user : recipients) {
            notifications.send(NotificationRequest.of(user, NotificationType.ANNOUNCEMENT, e.name() + ": " + title,
                    NotificationService.clip(preview, 280), e.path("wall"), eventId, "announcement:" + announcementId));
        }
    }

    // ------------------------------------------------------------------ greeting cards

    /** A delivered greeting card. {@code sender} is already "Someone" for anonymous cards. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void greetingCard(UUID eventId, UUID cardId, UUID recipientId, String sender) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        notifications.send(NotificationRequest.of(recipientId, NotificationType.GREETING_CARD, sender + " sent you a Christmas card",
                "Open it in " + e.name() + ".", e.path("cards"), eventId, "card:" + cardId));
    }

    // ------------------------------------------------------------------ Christmas Wall

    /**
     * A comment on someone's wall post: in-app only, collapsed per post while unread. {@code commenter}
     * is already anonymised by the caller for anonymous comments.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void wallComment(UUID eventId, UUID postId, UUID commentId, UUID postAuthorId, String commenter, String preview) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        notifications.send(new NotificationRequest(postAuthorId, NotificationType.WALL_COMMENT, commenter + " commented on your wall post",
                NotificationService.clip(preview, 200), e.path("wall"), eventId, "wall-comment:" + commentId, "wall-comments:" + postId, null));
    }

    /** Reported wall content: one collapsed in-app note per organizer and event. Nothing about the reporter. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void wallReported(UUID eventId, UUID reportId) {
        EventInfo e = event(eventId).orElse(null);
        if (e == null) {
            return;
        }
        for (UUID organizer : organizers(e.organizationId())) {
            notifications.send(new NotificationRequest(organizer, NotificationType.WALL_REPORT, "Wall content needs review",
                    "Someone reported a post or comment on the Christmas Wall of " + e.name() + ".", e.path("wall"), eventId,
                    "wall-report:" + reportId, "wall-reports:" + eventId, null));
        }
    }

    // ------------------------------------------------------------------ invitations

    /**
     * An organization invitation for someone who already has an account: an in-app note only (the
     * invitations module e-mails the link). The raw invitation link is never stored here.
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onInvitation(InvitationMessage message) {
        List<UUID> users = jdbc.query("select id from users where email = lower(?) and status = 'ACTIVE'", (rs, i) -> rs.getObject(1, UUID.class), message.toEmail());
        for (UUID user : users) {
            notifications.send(NotificationRequest.of(user, NotificationType.ORGANIZATION_INVITATION,
                    "You're invited to join " + NotificationService.clip(message.organizationName(), 120),
                    NotificationService.clip(message.inviterName(), 120) + " invited you to " + NotificationService.clip(message.organizationName(), 120)
                            + ". Use the link in the e-mail we sent you to accept.",
                    null, null, "invitation:" + message.invitationId() + ":" + message.sendCount()));
        }
    }

    // ------------------------------------------------------------------ recipients

    List<UUID> organizers(UUID organizationId) {
        return jdbc.query("select user_id from memberships where organization_id = ? and status = 'ACTIVE' and role in ('OWNER', 'ADMIN')",
                (rs, i) -> rs.getObject(1, UUID.class), organizationId);
    }

    /** Approved participants who are still active members; optionally pending ones too. */
    List<UUID> participants(UUID eventId, boolean includePending) {
        return jdbc.query("""
                select p.user_id from event_participants p
                join events e on e.id = p.event_id
                join memberships m on m.organization_id = e.organization_id and m.user_id = p.user_id and m.status = 'ACTIVE'
                where p.event_id = ? and (p.status = 'APPROVED' or (? and p.status = 'PENDING_APPROVAL'))
                """, (rs, i) -> rs.getObject(1, UUID.class), eventId, includePending);
    }
}

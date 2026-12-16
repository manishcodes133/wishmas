package com.wishmas.participants;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Append-only record of a participant management action. {@code actorUserId} is the person who acted. */
@Entity
@Table(name = "event_participant_actions")
public class ParticipantAction {

    public enum Type { JOINED, REQUESTED, ADDED, APPROVED, REJECTED, WITHDREW, REMOVED, ONBOARDED }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "participant_id", nullable = false, updatable = false)
    private UUID participantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, updatable = false)
    private Type action;

    @Column(name = "actor_user_id", updatable = false)
    private UUID actorUserId;

    @Column(name = "reason", updatable = false)
    private String reason;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected ParticipantAction() {}

    ParticipantAction(UUID eventId, UUID participantId, Type action, UUID actorUserId, String reason, Instant occurredAt) {
        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.participantId = participantId;
        this.action = action;
        this.actorUserId = actorUserId;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }
}

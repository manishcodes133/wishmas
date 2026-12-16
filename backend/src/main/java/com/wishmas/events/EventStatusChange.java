package com.wishmas.events;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One append-only row of an event's lifecycle history. {@code actorUserId} is null for scheduled changes. */
@Entity
@Table(name = "event_status_changes")
public class EventStatusChange {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", updatable = false)
    private EventStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, updatable = false)
    private EventStatus toStatus;

    @Column(name = "actor_user_id", updatable = false)
    private UUID actorUserId;

    @Column(name = "reason", updatable = false)
    private String reason;

    @Column(name = "override_used", nullable = false, updatable = false)
    private boolean overrideUsed;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected EventStatusChange() {}

    EventStatusChange(UUID eventId, EventStatus from, EventStatus to, UUID actorUserId, String reason, boolean overrideUsed, Instant at) {
        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.fromStatus = from;
        this.toStatus = to;
        this.actorUserId = actorUserId;
        this.reason = reason;
        this.overrideUsed = overrideUsed;
        this.occurredAt = at;
    }

    public UUID getEventId() {
        return eventId;
    }

    public EventStatus getFromStatus() {
        return fromStatus;
    }

    public EventStatus getToStatus() {
        return toStatus;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getReason() {
        return reason;
    }

    public boolean isOverrideUsed() {
        return overrideUsed;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}

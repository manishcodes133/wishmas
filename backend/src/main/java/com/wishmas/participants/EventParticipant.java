package com.wishmas.participants;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A person's place in one event. There is exactly one row per event and user (unique constraint);
 * re-joining after withdrawing reuses it. Status changes only through {@link ParticipantService}.
 */
@Entity
@Table(name = "event_participants")
public class EventParticipant extends BaseEntity {

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ParticipantStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    private ParticipantSource source;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    @Column(name = "decided_by_user_id")
    private UUID decidedByUserId;

    @Column(name = "decision_reason")
    private String decisionReason;

    @Column(name = "onboarding_completed_at")
    private Instant onboardingCompletedAt;

    protected EventParticipant() {}

    EventParticipant(UUID eventId, UUID userId) {
        this.eventId = eventId;
        this.userId = userId;
    }

    /** (Re-)registers, clearing any earlier outcome. Approved at once unless {@code needsApproval}. */
    void register(ParticipantSource source, boolean needsApproval, UUID decidedBy, Instant now) {
        this.source = source;
        this.registeredAt = now;
        this.rejectedAt = null;
        this.withdrawnAt = null;
        this.removedAt = null;
        this.decisionReason = null;
        this.onboardingCompletedAt = null;
        this.decidedByUserId = needsApproval ? null : decidedBy;
        this.status = needsApproval ? ParticipantStatus.PENDING_APPROVAL : ParticipantStatus.APPROVED;
        this.approvedAt = needsApproval ? null : now;
    }

    void approve(UUID organizer, Instant now) {
        status = ParticipantStatus.APPROVED;
        approvedAt = now;
        decidedByUserId = organizer;
    }

    void reject(UUID organizer, String reason, Instant now) {
        status = ParticipantStatus.REJECTED;
        rejectedAt = now;
        decidedByUserId = organizer;
        decisionReason = reason;
    }

    void withdraw(Instant now) {
        status = ParticipantStatus.WITHDRAWN;
        withdrawnAt = now;
    }

    void remove(UUID organizer, String reason, Instant now) {
        status = ParticipantStatus.REMOVED;
        removedAt = now;
        decidedByUserId = organizer;
        decisionReason = reason;
    }

    void completeOnboarding(Instant now) {
        onboardingCompletedAt = now;
    }

    public UUID getEventId() { return eventId; }

    public UUID getUserId() { return userId; }

    public ParticipantStatus getStatus() { return status; }

    public ParticipantSource getSource() { return source; }

    public Instant getRegisteredAt() { return registeredAt; }

    public Instant getApprovedAt() { return approvedAt; }

    public Instant getRejectedAt() { return rejectedAt; }

    public Instant getWithdrawnAt() { return withdrawnAt; }

    public Instant getRemovedAt() { return removedAt; }

    public String getDecisionReason() { return decisionReason; }

    public Instant getOnboardingCompletedAt() { return onboardingCompletedAt; }
}

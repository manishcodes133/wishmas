package com.wishmas.invitations;

import com.wishmas.common.persistence.BaseEntity;
import com.wishmas.memberships.MembershipRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * An invitation to join an organization. Only the SHA-256 hash of the token is stored. References
 * are plain ids. Never serialize this entity; map it to a DTO.
 */
@Entity
@Table(name = "organization_invitations")
public class OrganizationInvitation extends BaseEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "invitation_type", nullable = false, updatable = false)
    private InvitationType type;

    @Column(name = "invited_email", nullable = false, updatable = false)
    private String invitedEmail;

    @Column(name = "invited_by_user_id", nullable = false, updatable = false)
    private UUID invitedByUserId;

    @Column(name = "accepted_by_user_id")
    private UUID acceptedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "membership_role", nullable = false, updatable = false)
    private MembershipRole membershipRole;

    @Column(name = "personal_message", updatable = false)
    private String personalMessage;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private InvitationStatus status = InvitationStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false)
    private DeliveryStatus deliveryStatus;

    @Column(name = "send_count", nullable = false)
    private int sendCount;

    @Column(name = "last_sent_at")
    private Instant lastSentAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "declined_at")
    private Instant declinedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected OrganizationInvitation() {}

    public OrganizationInvitation(
            UUID organizationId,
            InvitationType type,
            String invitedEmail,
            UUID invitedByUserId,
            MembershipRole membershipRole,
            String personalMessage,
            String tokenHash,
            Instant expiresAt,
            boolean emailed,
            Instant now) {
        this.organizationId = organizationId;
        this.type = type;
        this.invitedEmail = invitedEmail;
        this.invitedByUserId = invitedByUserId;
        this.membershipRole = membershipRole;
        this.personalMessage = personalMessage;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.deliveryStatus = emailed ? DeliveryStatus.QUEUED : DeliveryStatus.NOT_SENT;
        this.sendCount = 1;
        this.lastSentAt = now;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public InvitationType getType() {
        return type;
    }

    public String getInvitedEmail() {
        return invitedEmail;
    }

    public UUID getInvitedByUserId() {
        return invitedByUserId;
    }

    public UUID getAcceptedByUserId() {
        return acceptedByUserId;
    }

    public MembershipRole getMembershipRole() {
        return membershipRole;
    }

    public String getPersonalMessage() {
        return personalMessage;
    }

    public InvitationStatus getStatus() {
        return status;
    }

    public DeliveryStatus getDeliveryStatus() {
        return deliveryStatus;
    }

    public int getSendCount() {
        return sendCount;
    }

    public Instant getLastSentAt() {
        return lastSentAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public Instant getDeclinedAt() {
        return declinedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public boolean isPending() {
        return status == InvitationStatus.PENDING;
    }

    /** What the invitation is right now: a PENDING row past its expiry is EXPIRED. */
    public InvitationStatus effectiveStatus(Instant now) {
        return status == InvitationStatus.PENDING && !expiresAt.isAfter(now) ? InvitationStatus.EXPIRED : status;
    }

    /** True when it can still be accepted or declined. */
    public boolean isUsable(Instant now) {
        return effectiveStatus(now) == InvitationStatus.PENDING;
    }

    /** Replaces the token (the old link stops working immediately) and restarts the expiry window. */
    public void rotate(String newTokenHash, Instant newExpiry, boolean emailed, Instant now) {
        this.tokenHash = newTokenHash;
        this.expiresAt = newExpiry;
        this.deliveryStatus = emailed ? DeliveryStatus.QUEUED : DeliveryStatus.NOT_SENT;
        this.sendCount++;
        this.lastSentAt = now;
    }

    public void accept(UUID userId, Instant now) {
        this.status = InvitationStatus.ACCEPTED;
        this.acceptedByUserId = userId;
        this.acceptedAt = now;
    }

    public void decline(Instant now) {
        this.status = InvitationStatus.DECLINED;
        this.declinedAt = now;
    }

    public void revoke(Instant now) {
        this.status = InvitationStatus.REVOKED;
        this.revokedAt = now;
    }
}

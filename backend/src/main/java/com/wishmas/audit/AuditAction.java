package com.wishmas.audit;

/** Recorded actions. The scope says who acted: an organization role, platform staff, or the system. */
public enum AuditAction {
    // organizations
    ORGANIZATION_CREATED(AuditScope.ORGANIZATION),
    ORGANIZATION_ARCHIVED(AuditScope.ORGANIZATION),
    ORGANIZATION_RESTORED(AuditScope.ORGANIZATION),
    MEMBER_ROLE_CHANGED(AuditScope.ORGANIZATION),
    MEMBER_STATUS_CHANGED(AuditScope.ORGANIZATION),
    MEMBER_REMOVED(AuditScope.ORGANIZATION),
    INVITATIONS_CREATED(AuditScope.ORGANIZATION),
    INVITATION_RESENT(AuditScope.ORGANIZATION),
    INVITATION_REVOKED(AuditScope.ORGANIZATION),
    // events
    EVENT_CREATED(AuditScope.ORGANIZATION),
    EVENT_CANCELLED(AuditScope.ORGANIZATION),
    MATCHING_EXECUTED(AuditScope.ORGANIZATION),
    REMATCH_EXECUTED(AuditScope.ORGANIZATION),
    EVENT_REVEALED(AuditScope.ORGANIZATION),
    EVENT_REVEALED_SCHEDULED(AuditScope.SYSTEM),
    // platform administration
    USER_SUSPENDED(AuditScope.PLATFORM),
    USER_REINSTATED(AuditScope.PLATFORM),
    PLATFORM_ROLE_CHANGED(AuditScope.PLATFORM),
    ORGANIZATION_SUSPENDED(AuditScope.PLATFORM),
    ORGANIZATION_UNSUSPENDED(AuditScope.PLATFORM),
    EVENT_CANCELLED_BY_PLATFORM(AuditScope.PLATFORM),
    // moderation
    USER_REPORTED(AuditScope.ORGANIZATION),
    MODERATION_STATUS_CHANGED(AuditScope.PLATFORM),
    MODERATION_NOTE_ADDED(AuditScope.PLATFORM),
    MODERATION_CONTENT_VIEWED(AuditScope.PLATFORM),
    MODERATION_IDENTITY_REVEALED(AuditScope.PLATFORM),
    MODERATION_CONTENT_HIDDEN(AuditScope.PLATFORM);

    private final AuditScope scope;

    AuditAction(AuditScope scope) {
        this.scope = scope;
    }

    public AuditScope scope() {
        return scope;
    }
}

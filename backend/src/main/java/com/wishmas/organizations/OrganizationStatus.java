package com.wishmas.organizations;

public enum OrganizationStatus {
    ACTIVE,
    /** Set by platform moderation (later phase): read-only for everyone, owner cannot lift it. */
    SUSPENDED,
    /** Set by the owner: read-only until the owner restores it. */
    ARCHIVED
}

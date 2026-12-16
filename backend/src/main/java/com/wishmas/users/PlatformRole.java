package com.wishmas.users;

/**
 * Platform-wide role, independent of any organization membership (organization roles are
 * OWNER / ADMIN / MEMBER on {@code memberships}). Granted only by a platform admin or in the database.
 */
public enum PlatformRole {
    USER,
    /** Reviews reports. No access to private content without a recorded justification. */
    PLATFORM_MODERATOR,
    /** Everything a moderator can do, plus user, organization and event administration and the audit log. */
    PLATFORM_ADMIN;

    public boolean isStaff() {
        return this != USER;
    }
}

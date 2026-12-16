package com.wishmas.memberships;

public enum MembershipStatus {
    /** Normal access. */
    ACTIVE,
    /** Kept on record but grants no access until reactivated. */
    SUSPENDED,
    /** The user left or was removed. The row is kept so history and re-joining stay consistent. */
    LEFT
}

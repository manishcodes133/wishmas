package com.wishmas.memberships;

/** Organization-level role. Independent of the platform role on the account. */
public enum MembershipRole {
    OWNER,
    ADMIN,
    MEMBER;

    /** True when this role is at least as privileged as {@code other}. */
    public boolean atLeast(MembershipRole other) {
        return ordinal() <= other.ordinal();
    }
}

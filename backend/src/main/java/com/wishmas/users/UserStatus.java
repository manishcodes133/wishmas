package com.wishmas.users;

public enum UserStatus {
    ACTIVE,
    DISABLED,
    /** Suspended by a platform admin: cannot sign in, and existing sessions are rejected. */
    SUSPENDED
}

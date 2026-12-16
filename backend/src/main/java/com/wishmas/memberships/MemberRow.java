package com.wishmas.memberships;

import java.time.Instant;
import java.util.UUID;

/**
 * One row of the member list, fetched with a single join (no per-member lookups). Only fields that
 * are safe to show other members: no e-mail, phone or legal name.
 */
public record MemberRow(
        UUID membershipId,
        UUID userId,
        MembershipRole role,
        MembershipStatus status,
        Instant joinedAt,
        String displayName,
        String fullName,
        boolean hasAvatar) {

    public String effectiveName() {
        return displayName != null && !displayName.isBlank() ? displayName : fullName;
    }
}

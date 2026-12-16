package com.wishmas.memberships;

import java.time.Instant;
import java.util.UUID;

/** One entry of "my organizations", including the caller's role and the member count, in one query. */
public record OrganizationRow(
        UUID organizationId,
        String name,
        String slug,
        String type,
        String logoUrl,
        String status,
        Instant organizationCreatedAt,
        MembershipRole role,
        MembershipStatus membershipStatus,
        Instant joinedAt,
        long memberCount) {}

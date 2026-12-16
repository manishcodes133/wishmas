package com.wishmas.organizations;

import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import com.wishmas.memberships.OrganizationRow;
import java.time.Instant;
import java.util.UUID;

/** One entry of the caller's organization list. */
public record OrganizationSummary(
        UUID id,
        String name,
        String slug,
        OrganizationType type,
        String logoUrl,
        OrganizationStatus status,
        MembershipRole role,
        MembershipStatus membershipStatus,
        long memberCount,
        Instant joinedAt,
        Instant createdAt) {

    static OrganizationSummary from(OrganizationRow row) {
        return new OrganizationSummary(
                row.organizationId(),
                row.name(),
                row.slug(),
                OrganizationType.valueOf(row.type()),
                row.logoUrl(),
                OrganizationStatus.valueOf(row.status()),
                row.role(),
                row.membershipStatus(),
                row.memberCount(),
                row.joinedAt(),
                row.organizationCreatedAt());
    }
}

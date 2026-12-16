package com.wishmas.organizations;

import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Organization details as seen by one caller. Fields that are private to members are null for others. */
@Schema(name = "Organization")
public record OrganizationResponse(
        UUID id,
        String name,
        String slug,
        String description,
        OrganizationType type,
        String logoUrl,
        @Schema(description = "Members only") String contactEmail,
        String websiteUrl,
        OrganizationVisibility visibility,
        OrganizationStatus status,
        @Schema(description = "User id of the owner. Members only") UUID ownerId,
        long memberCount,
        @Schema(description = "The caller's role, or null when the caller is not a member") MembershipRole currentUserRole,
        MembershipStatus currentUserMembershipStatus,
        Permissions permissions,
        Instant createdAt,
        Instant updatedAt) {}

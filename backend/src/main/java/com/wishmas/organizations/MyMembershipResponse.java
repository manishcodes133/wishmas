package com.wishmas.organizations;

import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import java.time.Instant;
import java.util.UUID;

/** The caller's own membership in one organization. */
public record MyMembershipResponse(
        UUID membershipId, UUID organizationId, MembershipRole role, MembershipStatus status, Instant joinedAt) {

    static MyMembershipResponse from(Membership membership) {
        return new MyMembershipResponse(
                membership.getId(), membership.getOrganizationId(), membership.getRole(), membership.getStatus(), membership.getJoinedAt());
    }
}

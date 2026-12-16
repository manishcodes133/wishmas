package com.wishmas.organizations;

import com.wishmas.memberships.MemberRow;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * A member as other members see them. Deliberately contains no e-mail, phone number, legal name or
 * other private profile data.
 */
@Schema(name = "OrganizationMember")
public record MemberResponse(
        UUID membershipId,
        UUID userId,
        String displayName,
        boolean hasAvatar,
        MembershipRole role,
        MembershipStatus status,
        Instant joinedAt,
        @Schema(description = "True for the caller's own row") boolean isCurrentUser) {

    static MemberResponse from(MemberRow row, UUID currentUserId) {
        return new MemberResponse(
                row.membershipId(),
                row.userId(),
                row.effectiveName(),
                row.hasAvatar(),
                row.role(),
                row.status(),
                row.joinedAt(),
                row.userId().equals(currentUserId));
    }
}

package com.wishmas.invitations;

import com.wishmas.memberships.MembershipRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * What the holder of an invitation link may see. Deliberately small: no ids, no token hash, no
 * contact details, and the invited address is masked.
 */
@Schema(name = "InvitationPreview")
public record InvitationPreview(
        InvitationStatus status,
        @Schema(description = "Null for revoked invitations") String organizationName,
        String organizationDescription,
        String organizationLogoUrl,
        InvitationType type,
        MembershipRole role,
        @Schema(description = "Display name of the inviter") String invitedBy,
        @Schema(description = "e.g. j***@example.com") String invitedEmailHint,
        Instant expiresAt) {}

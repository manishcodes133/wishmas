package com.wishmas.invitations;

import com.wishmas.memberships.MembershipRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** An invitation as an organization administrator sees it. Never contains the token or its hash. */
@Schema(name = "Invitation")
public record InvitationResponse(
        UUID id,
        String invitedEmail,
        MembershipRole role,
        InvitationType type,
        @Schema(description = "PENDING invitations past their expiry are reported as EXPIRED") InvitationStatus status,
        DeliveryStatus deliveryStatus,
        @Schema(description = "Display name of the person who invited") String invitedBy,
        Instant createdAt,
        Instant expiresAt,
        Instant lastSentAt,
        int sendCount,
        Instant acceptedAt,
        Instant declinedAt,
        Instant revokedAt,
        @Schema(description = "Whether the caller may resend or revoke it") boolean canManage) {}

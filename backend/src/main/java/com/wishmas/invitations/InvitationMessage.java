package com.wishmas.invitations;

import com.wishmas.memberships.MembershipRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Everything the invitation e-mail needs. {@code link} carries the raw token, which exists nowhere
 * else, so {@code toString} prints neither it nor the recipient.
 */
public record InvitationMessage(
        UUID invitationId,
        int sendCount,
        String toEmail,
        String organizationName,
        String inviterName,
        MembershipRole role,
        String personalMessage,
        Instant expiresAt,
        String link) {

    @Override
    public String toString() {
        return "InvitationMessage[invitationId=" + invitationId + ", sendCount=" + sendCount + "]";
    }
}

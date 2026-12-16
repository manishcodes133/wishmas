package com.wishmas.invitations;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Per-recipient outcome of a (possibly bulk) invite request. A failed recipient is reported, never hidden. */
@Schema(name = "InvitationResult")
public record InvitationResult(
        String email,
        Outcome outcome,
        String message,
        InvitationResponse invitation,
        @Schema(description = "Only present for link-only invitations, only in this response. Treat as a secret.") String inviteLink) {

    public enum Outcome {
        CREATED,
        ALREADY_MEMBER,
        ALREADY_INVITED,
        PENDING_LIMIT_REACHED,
        RATE_LIMITED,
        FAILED
    }

    @Schema(name = "InvitationBatchResult")
    public record Batch(List<InvitationResult> results, int created, int failed) {}

    /** Result of resend: the refreshed invitation, plus a link only when no e-mail was requested. */
    @Schema(name = "InvitationResendResult")
    public record Resent(InvitationResponse invitation, String inviteLink) {}
}

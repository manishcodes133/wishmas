package com.wishmas.invitations;

import com.wishmas.memberships.MembershipRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The inviter is taken from the access token and the organization from the URL, never from this body. */
@Schema(name = "CreateInvitationRequest")
public record CreateInvitationRequest(
        @NotEmpty
                @Size(max = 100, message = "too many addresses in one request")
                List<@NotBlank @Size(max = 254) @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "must be a valid email address") String> emails,
        @Schema(description = "ADMIN or MEMBER (default MEMBER). Ownership can never be granted by invitation.") MembershipRole role,
        @Size(max = 500) @Pattern(regexp = "^[^<>\\p{Cntrl}]*(?:[\\r\\n]+[^<>\\p{Cntrl}]*)*$", message = "contains invalid characters") String message,
        @Schema(description = "true (default): e-mail the invitation. false: no e-mail; the one-time link is returned to you.")
                Boolean sendEmail) {

    boolean emailInvitation() {
        return sendEmail == null || sendEmail;
    }

    MembershipRole roleOrDefault() {
        return role == null ? MembershipRole.MEMBER : role;
    }
}

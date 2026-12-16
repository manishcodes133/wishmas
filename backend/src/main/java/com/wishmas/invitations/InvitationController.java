package com.wishmas.invitations;

import com.wishmas.common.api.PageResponse;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Invitation management for one organization (owners and admins). */
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/invitations")
@Tag(name = "Invitations", description = "Inviting people to an organization")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class InvitationController {

    private final InvitationService invitations;

    public InvitationController(InvitationService invitations) {
        this.invitations = invitations;
    }

    @PostMapping
    @Operation(summary = "Invite one or more people. Returns a result per address (200 even when some fail).")
    public InvitationResult.Batch create(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @Valid @RequestBody CreateInvitationRequest request) {
        return invitations.create(organizationId, CurrentUser.id(jwt), request);
    }

    @GetMapping
    @Operation(summary = "List invitations (owner/admin). Filter by status, search by e-mail, newest first by default")
    public PageResponse<InvitationResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "desc") String order,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return invitations.list(organizationId, CurrentUser.id(jwt), status, search, order, page, size);
    }

    @PostMapping("/{invitationId}/resend")
    @Operation(summary = "Resend a pending invitation with a fresh token (cooldown and rate limited). sendEmail=false returns a one-time link")
    public InvitationResult.Resent resend(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @PathVariable UUID invitationId,
            @RequestParam(defaultValue = "true") boolean sendEmail) {
        return invitations.resend(organizationId, invitationId, CurrentUser.id(jwt), sendEmail);
    }

    @DeleteMapping("/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke a pending invitation; its link stops working immediately")
    public void revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @PathVariable UUID invitationId) {
        invitations.revoke(organizationId, invitationId, CurrentUser.id(jwt));
    }
}

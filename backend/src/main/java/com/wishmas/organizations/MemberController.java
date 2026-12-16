package com.wishmas.organizations;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Membership management inside one organization. */
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}")
@Tag(name = "Memberships", description = "Members and organization-level roles")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class MemberController {

    private final MemberService members;

    public MemberController(MemberService members) {
        this.members = members;
    }

    @GetMapping("/members")
    @Operation(summary = "List members (paginated; active members only can see this)")
    public PageResponse<MemberResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return members.list(organizationId, CurrentUser.id(jwt), page, size);
    }

    @GetMapping("/members/me")
    @Operation(summary = "My membership and role in this organization")
    public MyMembershipResponse mine(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
        return members.mine(organizationId, CurrentUser.id(jwt));
    }

    @PutMapping("/members/{membershipId}/role")
    @Operation(summary = "Change a member's role between ADMIN and MEMBER (owner only)")
    public MemberService.MemberResponseLite changeRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        return members.changeRole(organizationId, membershipId, CurrentUser.id(jwt), request);
    }

    @PutMapping("/members/{membershipId}/status")
    @Operation(summary = "Suspend or reinstate a member (owner: admins and members; admin: members)")
    public MemberService.MemberResponseLite changeStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @Valid @RequestBody UpdateMemberStatusRequest request) {
        return members.changeStatus(organizationId, membershipId, CurrentUser.id(jwt), request);
    }

    @DeleteMapping("/members/{membershipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a member (owner: admins and members; admin: members). The owner cannot be removed")
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @PathVariable UUID membershipId) {
        members.remove(organizationId, membershipId, CurrentUser.id(jwt));
    }

    @PostMapping("/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Leave this organization (the owner cannot)")
    public void leave(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
        members.leave(organizationId, CurrentUser.id(jwt));
    }
}

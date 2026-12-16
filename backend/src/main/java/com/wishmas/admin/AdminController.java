package com.wishmas.admin;

import com.wishmas.admin.AdminDtos.EventRow;
import com.wishmas.admin.AdminDtos.OrganizationRow;
import com.wishmas.admin.AdminDtos.Overview;
import com.wishmas.admin.AdminDtos.ReasonRequest;
import com.wishmas.admin.AdminDtos.RoleRequest;
import com.wishmas.admin.AdminDtos.UserRow;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Platform administration", description = "Platform staff only; separate from organization roles (see docs/PLATFORM_ADMIN.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class AdminController {

    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/overview")
    @Operation(summary = "Staff: operational overview (counts only)")
    public Overview overview(@AuthenticationPrincipal Jwt jwt) {
        return admin.overview(CurrentUser.id(jwt));
    }

    @GetMapping("/users")
    @Operation(summary = "Admins: search users")
    public PageResponse<UserRow> users(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.users(CurrentUser.id(jwt), q, role, status, page, size);
    }

    @PostMapping("/users/{userId}/suspend")
    @Operation(summary = "Admins: suspend an account (signs it out everywhere)")
    public UserRow suspend(@PathVariable UUID userId, @Valid @RequestBody ReasonRequest request, @AuthenticationPrincipal Jwt jwt) {
        return admin.suspendUser(CurrentUser.id(jwt), userId, request.reason());
    }

    @PostMapping("/users/{userId}/reinstate")
    @Operation(summary = "Admins: lift a suspension")
    public UserRow reinstate(@PathVariable UUID userId, @Valid @RequestBody ReasonRequest request, @AuthenticationPrincipal Jwt jwt) {
        return admin.reinstateUser(CurrentUser.id(jwt), userId, request.reason());
    }

    @PutMapping("/users/{userId}/role")
    @Operation(summary = "Admins: change a user's platform role")
    public UserRow role(@PathVariable UUID userId, @Valid @RequestBody RoleRequest request, @AuthenticationPrincipal Jwt jwt) {
        return admin.changeRole(CurrentUser.id(jwt), userId, request.role());
    }

    @GetMapping("/organizations")
    @Operation(summary = "Admins: search organizations")
    public PageResponse<OrganizationRow> organizations(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.organizations(CurrentUser.id(jwt), q, status, page, size);
    }

    @PostMapping("/organizations/{organizationId}/suspend")
    @Operation(summary = "Admins: suspend an organization (read-only for everyone)")
    public OrganizationRow suspendOrganization(@PathVariable UUID organizationId, @Valid @RequestBody ReasonRequest request, @AuthenticationPrincipal Jwt jwt) {
        return admin.suspendOrganization(CurrentUser.id(jwt), organizationId, request.reason());
    }

    @PostMapping("/organizations/{organizationId}/unsuspend")
    @Operation(summary = "Admins: lift an organization's suspension")
    public OrganizationRow unsuspendOrganization(@PathVariable UUID organizationId, @Valid @RequestBody ReasonRequest request, @AuthenticationPrincipal Jwt jwt) {
        return admin.unsuspendOrganization(CurrentUser.id(jwt), organizationId, request.reason());
    }

    @GetMapping("/events")
    @Operation(summary = "Admins: search events across organizations")
    public PageResponse<EventRow> events(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return admin.events(CurrentUser.id(jwt), q, status, page, size);
    }

    @PostMapping("/events/{eventId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Admins: cancel an event")
    public void cancelEvent(@PathVariable UUID eventId, @Valid @RequestBody ReasonRequest request, @AuthenticationPrincipal Jwt jwt) {
        admin.cancelEvent(CurrentUser.id(jwt), eventId, request.reason());
    }
}

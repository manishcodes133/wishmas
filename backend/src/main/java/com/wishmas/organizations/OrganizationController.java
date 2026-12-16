package com.wishmas.organizations;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Organizations and private groups. The acting user is always taken from the access token. */
@RestController
@RequestMapping("/api/v1/organizations")
@Tag(name = "Organizations", description = "Organizations, companies and private groups")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class OrganizationController {

    private final OrganizationService organizations;

    public OrganizationController(OrganizationService organizations) {
        this.organizations = organizations;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an organization; the caller becomes its owner")
    public OrganizationResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateOrganizationRequest request) {
        return organizations.create(CurrentUser.id(jwt), request);
    }

    @GetMapping
    @Operation(summary = "List the organizations where I am an active member")
    public List<OrganizationSummary> mine(@AuthenticationPrincipal Jwt jwt) {
        return organizations.listMine(CurrentUser.id(jwt));
    }

    @GetMapping("/{organizationId}")
    @Operation(summary = "View an organization (404 if it is private and I am not a member)")
    public OrganizationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
        return organizations.get(organizationId, CurrentUser.id(jwt));
    }

    @PutMapping("/{organizationId}")
    @Operation(summary = "Update details (owner/admin; type and visibility are owner-only)")
    public OrganizationResponse update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @Valid @RequestBody UpdateOrganizationRequest request) {
        return organizations.update(organizationId, CurrentUser.id(jwt), request);
    }

    @PutMapping("/{organizationId}/status")
    @Operation(summary = "Archive or restore an organization (owner only)")
    public OrganizationResponse changeStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @Valid @RequestBody ChangeOrganizationStatusRequest request) {
        return organizations.changeStatus(organizationId, CurrentUser.id(jwt), request);
    }
}

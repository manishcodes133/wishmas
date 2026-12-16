package com.wishmas.organizations;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Creates an organization. There is intentionally no owner, slug or member field: the owner is the
 * authenticated caller and the slug is generated.
 */
public record CreateOrganizationRequest(
        @NotBlank @Size(min = 2, max = 100) @Pattern(regexp = OrganizationInput.TEXT, message = "contains invalid characters")
                String name,
        @NotNull OrganizationType type,
        @Size(max = 1000) @Pattern(regexp = OrganizationInput.MULTILINE, message = "contains invalid characters")
                String description,
        @Size(max = 500) @Pattern(regexp = OrganizationInput.HTTPS_URL, message = "must be a valid https:// link")
                String logoUrl,
        @Size(max = 254) @Email String contactEmail,
        @Size(max = 500) @Pattern(regexp = OrganizationInput.HTTPS_URL, message = "must be a valid https:// link")
                String websiteUrl,
        /** Defaults to PRIVATE when omitted. */
        OrganizationVisibility visibility) {}

package com.wishmas.organizations;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Replaces the editable details. Owners may change everything; admins may change everything except
 * {@code type} and {@code visibility} (sending a different value is rejected with 403).
 */
public record UpdateOrganizationRequest(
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
        @NotNull OrganizationVisibility visibility) {}

package com.wishmas.organizations;

import jakarta.validation.constraints.NotNull;

/** Owner action: archive (read-only) or restore. SUSPENDED is a moderation state and cannot be set here. */
public record ChangeOrganizationStatusRequest(@NotNull OrganizationStatus status) {}

package com.wishmas.organizations;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What the caller may do, computed on the server so the UI never has to re-implement the rules.
 * The UI uses these only to decide which controls to show; every action is re-checked on the server.
 */
@Schema(name = "OrganizationPermissions")
public record Permissions(
        boolean canUpdateDetails,
        @Schema(description = "Change type and visibility (owner only)") boolean canChangeTypeAndVisibility,
        boolean canViewMembers,
        boolean canManageMembers,
        @Schema(description = "Change roles (owner only)") boolean canChangeRoles,
        @Schema(description = "Archive or restore (owner only)") boolean canArchive,
        boolean canLeave) {

    public static final Permissions NONE = new Permissions(false, false, false, false, false, false, false);
}

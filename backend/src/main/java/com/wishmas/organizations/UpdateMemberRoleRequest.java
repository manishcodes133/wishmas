package com.wishmas.organizations;

import com.wishmas.memberships.MembershipRole;
import jakarta.validation.constraints.NotNull;

/** The new role. OWNER is rejected: ownership can only change through a transfer (not in this phase). */
public record UpdateMemberRoleRequest(@NotNull MembershipRole role) {}

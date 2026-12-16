package com.wishmas.organizations;

import com.wishmas.memberships.MembershipStatus;
import jakarta.validation.constraints.NotNull;

/** ACTIVE (reinstate) or SUSPENDED. Leaving/removal has its own endpoints. */
public record UpdateMemberStatusRequest(@NotNull MembershipStatus status) {}

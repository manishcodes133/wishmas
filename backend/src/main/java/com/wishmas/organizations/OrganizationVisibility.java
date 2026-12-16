package com.wishmas.organizations;

/**
 * PRIVATE: only active members can see that the organization exists.
 * PUBLIC: any signed-in user can see its basic details (never its members); joining is by
 * invitation, which arrives in a later phase.
 */
public enum OrganizationVisibility {
    PRIVATE,
    PUBLIC
}

package com.wishmas.invitations;

import com.wishmas.memberships.MembershipRole;
import java.util.UUID;

/** Result of accepting an invitation: where to send the user next. */
public record InvitationAcceptance(UUID organizationId, String organizationName, MembershipRole role) {}

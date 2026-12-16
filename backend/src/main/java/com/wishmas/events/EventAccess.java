package com.wishmas.events;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import com.wishmas.organizations.Organization;
import com.wishmas.organizations.OrganizationRepository;
import com.wishmas.organizations.OrganizationStatus;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Decides who may see or organize an event. An event id is never enough on its own: every check goes
 * through the event's organization and the caller's membership of it (from the access token).
 *
 * <ul>
 *   <li>Visible to ACTIVE members of the event's organization; drafts only to organizers.
 *   <li>Organizers are the organization's OWNER and ADMINs (no separate event-organizer table).
 *   <li>Anyone else gets 404 (the event's existence is not revealed); a suspended member gets 403.
 *   <li>Changes need an ACTIVE organization (archived/suspended organizations are read-only: 422).
 * </ul>
 */
@Component
public class EventAccess {

    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;

    EventAccess(OrganizationRepository organizations, MembershipRepository memberships) {
        this.organizations = organizations;
        this.memberships = memberships;
    }

    public record Context(Event event, Organization organization, MembershipRole role) {

        public boolean isOrganizer() {
            return role == MembershipRole.OWNER || role == MembershipRole.ADMIN;
        }

        public boolean organizationActive() {
            return organization.getStatus() == OrganizationStatus.ACTIVE;
        }
    }

    public Context view(Event event, UUID userId) {
        Organization organization = organizations.findById(event.getOrganizationId()).orElseThrow(EventAccess::notFound);
        Membership membership = memberships.findByOrganizationIdAndUserId(organization.getId(), userId).orElse(null);
        if (membership != null && membership.getStatus() == MembershipStatus.SUSPENDED) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Your membership of this organization is suspended");
        }
        if (membership == null || !membership.isActive()) {
            throw notFound();
        }
        Context context = new Context(event, organization, membership.getRole());
        if (event.getStatus() == EventStatus.DRAFT && !context.isOrganizer()) {
            throw notFound();
        }
        return context;
    }

    public Context organizer(Event event, UUID userId) {
        Context context = view(event, userId);
        if (!context.isOrganizer()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only the organization's owner and admins can manage events");
        }
        return context;
    }

    EventPermissions permissionsFor(Context context) {
        boolean manage = context.isOrganizer() && context.organizationActive();
        EventStatus status = context.event().getStatus();
        return new EventPermissions(
                context.isOrganizer(),
                manage && !status.isTerminal(),
                manage && status == EventStatus.DRAFT,
                manage && status == EventStatus.UPCOMING,
                manage && status == EventStatus.REGISTRATION_OPEN,
                manage && !status.isTerminal());
    }

    public static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Event");
    }
}

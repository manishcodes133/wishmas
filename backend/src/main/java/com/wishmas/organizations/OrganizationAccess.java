package com.wishmas.organizations;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The single place where "may this user do this to this organization?" is decided. Services call
 * these methods instead of repeating checks; controllers never decide permissions themselves.
 *
 * <p>The caller's identity always comes from the validated access token (never from a request body),
 * and the organization id from the URL is always combined with that identity, so one tenant can never
 * reach another tenant's data by guessing ids.
 *
 * <p>Failure modes are deliberate:
 * <ul>
 *   <li>unknown organization, or a PRIVATE one the caller has no membership of: 404, so the
 *       existence of private organizations is not revealed;
 *   <li>a suspended member: 403 (they know it exists; they just get no access);
 *   <li>a member without the needed role: 403;
 *   <li>a write to an archived or suspended organization: 422.
 * </ul>
 */
@Component
public class OrganizationAccess {

    private static final String ORGANIZATION = "Organization";

    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;

    public OrganizationAccess(OrganizationRepository organizations, MembershipRepository memberships) {
        this.organizations = organizations;
        this.memberships = memberships;
    }

    /** The organization plus the caller's membership (null when they have none, or have left). */
    public record Context(Organization organization, Membership membership) {

        public boolean isActiveMember() {
            return membership != null && membership.isActive();
        }

        public MembershipRole role() {
            return isActiveMember() ? membership.getRole() : null;
        }

        public UUID organizationId() {
            return organization.getId();
        }
    }

    /**
     * Anyone who may <em>see</em> the organization: active members, and any signed-in user when the
     * organization is PUBLIC. Everyone else gets 404; a suspended member gets 403.
     */
    @Transactional(readOnly = true)
    public Context viewer(UUID organizationId, UUID userId) {
        Organization organization = organizations.findById(organizationId).orElseThrow(() -> new ResourceNotFoundException(ORGANIZATION));
        Membership membership = memberships.findByOrganizationIdAndUserId(organizationId, userId).orElse(null);
        if (membership != null && membership.getStatus() == MembershipStatus.LEFT) {
            membership = null;
        }
        Context context = new Context(organization, membership);
        if (membership != null && membership.getStatus() == MembershipStatus.SUSPENDED) {
            throw suspended();
        }
        if (!context.isActiveMember() && organization.getVisibility() != OrganizationVisibility.PUBLIC) {
            throw new ResourceNotFoundException(ORGANIZATION);
        }
        return context;
    }

    /** An ACTIVE member (any role). Non-members of a private organization get 404, of a public one 403. */
    @Transactional(readOnly = true)
    public Context member(UUID organizationId, UUID userId) {
        Context context = viewer(organizationId, userId);
        if (!context.isActiveMember()) {
            throw denied("You are not a member of this organization");
        }
        return context;
    }

    /** An ACTIVE member whose role is at least {@code minimum}. */
    @Transactional(readOnly = true)
    public Context withRole(UUID organizationId, UUID userId, MembershipRole minimum) {
        Context context = member(organizationId, userId);
        if (!context.role().atLeast(minimum)) {
            throw denied("You do not have permission to do this");
        }
        return context;
    }

    /** Rejects changes to organizations that are archived or suspended. */
    public void requireWritable(Organization organization) {
        if (organization.getStatus() != OrganizationStatus.ACTIVE) {
            throw new BusinessRuleException("This organization is " + organization.getStatus().name().toLowerCase() + " and is read-only");
        }
    }

    public Permissions permissionsFor(Context context) {
        if (!context.isActiveMember()) {
            return Permissions.NONE;
        }
        MembershipRole role = context.role();
        boolean writable = context.organization().getStatus() == OrganizationStatus.ACTIVE;
        boolean admin = role.atLeast(MembershipRole.ADMIN);
        boolean owner = role == MembershipRole.OWNER;
        // Archiving is the owner's way out of a read-only state, so it is not gated on `writable`.
        return new Permissions(
                admin && writable,
                owner && writable,
                true,
                admin && writable,
                owner && writable,
                owner && context.organization().getStatus() != OrganizationStatus.SUSPENDED,
                !owner);
    }

    static ApiException denied(String message) {
        return new ApiException(ErrorCode.ACCESS_DENIED, message);
    }

    private static ApiException suspended() {
        return new ApiException(ErrorCode.ACCESS_DENIED, "Your membership of this organization is suspended");
    }
}

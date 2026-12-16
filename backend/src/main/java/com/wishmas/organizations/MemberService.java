package com.wishmas.organizations;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Member listing and the privileged operations on memberships.
 *
 * <p>Rules (all enforced here, on the server):
 * <ul>
 *   <li>Only the OWNER changes roles, and only between ADMIN and MEMBER. Nobody can set or remove OWNER.
 *   <li>The OWNER can remove or suspend ADMINs and MEMBERs; an ADMIN can remove or suspend MEMBERs only.
 *   <li>Nobody can act on the OWNER's membership, and nobody can change their own role.
 *   <li>The OWNER cannot leave. Ownership transfer is out of scope for this phase.
 *   <li>Changes are refused while the organization is archived or suspended.
 * </ul>
 */
@Service
public class MemberService {

    static final int MAX_PAGE_SIZE = 100;

    private final MembershipRepository memberships;
    private final OrganizationAccess access;
    private final Clock clock;

    private final AuditLog audit;

    public MemberService(MembershipRepository memberships, OrganizationAccess access, Clock clock, AuditLog audit) {
        this.audit = audit;
        this.memberships = memberships;
        this.access = access;
        this.clock = clock;
    }

    /** Members see ACTIVE members; owners and admins also see SUSPENDED ones. */
    @Transactional(readOnly = true)
    public PageResponse<MemberResponse> list(UUID organizationId, UUID userId, int page, int size) {
        OrganizationAccess.Context context = access.member(organizationId, userId);
        List<MembershipStatus> visible = context.role().atLeast(MembershipRole.ADMIN)
                ? List.of(MembershipStatus.ACTIVE, MembershipStatus.SUSPENDED)
                : List.of(MembershipStatus.ACTIVE);
        PageRequest paging = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return PageResponse.from(memberships.findMemberRows(organizationId, visible, paging), row -> MemberResponse.from(row, userId));
    }

    /** The caller's own membership. A suspended member can still see that they are suspended. */
    @Transactional(readOnly = true)
    public MyMembershipResponse mine(UUID organizationId, UUID userId) {
        Membership membership = memberships
                .findByOrganizationIdAndUserId(organizationId, userId)
                .filter(m -> m.getStatus() != MembershipStatus.LEFT)
                .orElseThrow(() -> new ResourceNotFoundException("Membership"));
        return MyMembershipResponse.from(membership);
    }

    @Transactional
    public MemberResponseLite changeRole(UUID organizationId, UUID membershipId, UUID actorId, UpdateMemberRoleRequest request) {
        OrganizationAccess.Context context = access.withRole(organizationId, actorId, MembershipRole.OWNER);
        access.requireWritable(context.organization());
        Membership target = target(organizationId, membershipId);

        if (target.getUserId().equals(actorId)) {
            throw OrganizationAccess.denied("You cannot change your own role");
        }
        if (target.getRole() == MembershipRole.OWNER) {
            throw OrganizationAccess.denied("The owner's role cannot be changed");
        }
        if (request.role() == MembershipRole.OWNER) {
            throw new BusinessRuleException("Ownership cannot be assigned here; ownership transfer is not available yet");
        }
        if (target.getStatus() != MembershipStatus.ACTIVE) {
            throw new BusinessRuleException("Only active members can change role");
        }
        MembershipRole previous = target.getRole();
        target.setRole(request.role());
        memberships.flush();
        audit.of(AuditAction.MEMBER_ROLE_CHANGED, actorId).target("USER", target.getUserId()).organization(organizationId)
                .detail("from", previous).detail("to", request.role()).record();
        return MemberResponseLite.from(target);
    }

    @Transactional
    public MemberResponseLite changeStatus(UUID organizationId, UUID membershipId, UUID actorId, UpdateMemberStatusRequest request) {
        if (request.status() == MembershipStatus.LEFT) {
            throw new BusinessRuleException("Use the remove endpoint to remove a member");
        }
        Membership target = manageable(organizationId, membershipId, actorId);
        if (target.getStatus() == MembershipStatus.LEFT) {
            throw new BusinessRuleException("This person is no longer a member");
        }
        MembershipStatus previous = target.getStatus();
        target.changeStatus(request.status(), Instant.now(clock));
        memberships.flush();
        audit.of(AuditAction.MEMBER_STATUS_CHANGED, actorId).target("USER", target.getUserId()).organization(organizationId)
                .detail("from", previous).detail("to", request.status()).record();
        return MemberResponseLite.from(target);
    }

    /** Removes a member (their row is kept with status LEFT). Leaving yourself uses {@link #leave}. */
    @Transactional
    public void remove(UUID organizationId, UUID membershipId, UUID actorId) {
        Membership target = manageable(organizationId, membershipId, actorId);
        if (target.getStatus() == MembershipStatus.LEFT) {
            throw new ResourceNotFoundException("Membership");
        }
        target.changeStatus(MembershipStatus.LEFT, Instant.now(clock));
        memberships.flush();
        audit.of(AuditAction.MEMBER_REMOVED, actorId).target("USER", target.getUserId()).organization(organizationId).record();
    }

    /** A member leaves. The owner cannot: ownership must be transferred first (not yet available). */
    @Transactional
    public void leave(UUID organizationId, UUID userId) {
        Membership membership = memberships
                .findByOrganizationIdAndUserId(organizationId, userId)
                .filter(m -> m.getStatus() != MembershipStatus.LEFT)
                .orElseThrow(() -> new ResourceNotFoundException("Organization"));
        if (membership.getRole() == MembershipRole.OWNER) {
            throw new BusinessRuleException(
                    "The owner cannot leave. Ownership transfer is not available yet; archive the organization instead");
        }
        membership.changeStatus(MembershipStatus.LEFT, Instant.now(clock));
        memberships.flush();
    }

    /**
     * Shared guard for remove/suspend/reinstate: the actor must be an ADMIN or OWNER, the target must
     * be someone else and strictly below the actor, and the organization must be writable.
     */
    private Membership manageable(UUID organizationId, UUID membershipId, UUID actorId) {
        OrganizationAccess.Context context = access.withRole(organizationId, actorId, MembershipRole.ADMIN);
        access.requireWritable(context.organization());
        Membership target = target(organizationId, membershipId);

        if (target.getUserId().equals(actorId)) {
            throw new BusinessRuleException("Use \"leave\" to leave an organization");
        }
        if (target.getRole() == MembershipRole.OWNER) {
            throw OrganizationAccess.denied("The owner cannot be removed or suspended");
        }
        if (!context.role().atLeast(MembershipRole.OWNER) && target.getRole() != MembershipRole.MEMBER) {
            throw OrganizationAccess.denied("Admins can only manage regular members");
        }
        return target;
    }

    /** Looks the membership up inside the organization from the URL, so ids from other tenants are 404. */
    private Membership target(UUID organizationId, UUID membershipId) {
        return memberships.findByIdAndOrganizationId(membershipId, organizationId).orElseThrow(() -> new ResourceNotFoundException("Membership"));
    }

    /** Minimal result of a membership change; the client refreshes the member list afterwards. */
    public record MemberResponseLite(UUID membershipId, MembershipRole role, MembershipStatus status) {
        static MemberResponseLite from(Membership membership) {
            return new MemberResponseLite(membership.getId(), membership.getRole(), membership.getStatus());
        }
    }
}

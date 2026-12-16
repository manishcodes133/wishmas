package com.wishmas.invitations;

import com.wishmas.auth.TokenGenerator;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import com.wishmas.organizations.Organization;
import com.wishmas.organizations.OrganizationAccess;
import com.wishmas.organizations.OrganizationRepository;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import com.wishmas.users.UserStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a holder of an invitation link can do: look at it, accept it, decline it.
 *
 * <p>Accepting is the security-critical step. Inside one transaction, with the invitation row
 * locked (so concurrent attempts run one after another), it checks that the invitation is still
 * pending and unexpired, that the signed-in account IS the invited address and has verified it, that
 * the organization is still open, and that the inviter still holds the authority to grant the role;
 * then it creates (or reactivates) the membership and marks the invitation accepted. The unique
 * constraint on (organization, user) is the final backstop against duplicate memberships.
 */
@Service
public class InvitationLinkService {

    /** Tokens are 43 URL-safe characters; anything else cannot match and is rejected without a lookup. */
    private static final Pattern TOKEN_SHAPE = Pattern.compile("^[A-Za-z0-9_-]{20,128}$");

    private final OrganizationInvitationRepository invitations;
    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;
    private final UserRepository users;
    private final OrganizationAccess access;
    private final RateLimiter limiter;
    private final InvitationProperties props;
    private final Clock clock;

    InvitationLinkService(
            OrganizationInvitationRepository invitations,
            OrganizationRepository organizations,
            MembershipRepository memberships,
            UserRepository users,
            OrganizationAccess access,
            RateLimiter limiter,
            InvitationProperties props,
            Clock clock) {
        this.invitations = invitations;
        this.organizations = organizations;
        this.memberships = memberships;
        this.users = users;
        this.access = access;
        this.limiter = limiter;
        this.props = props;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public InvitationPreview preview(String token, String clientIp) {
        limiter.hit("invitation:lookup:ip", clientIp, props.lookupPerIpPerMinute(), Duration.ofMinutes(1));
        OrganizationInvitation invitation = find(token);
        Instant now = Instant.now(clock);
        InvitationStatus status = invitation.effectiveStatus(now);
        if (status == InvitationStatus.REVOKED) {
            // A revoked invitation reveals nothing about the organization.
            return new InvitationPreview(status, null, null, null, invitation.getType(), null, null, mask(invitation.getInvitedEmail()), invitation.getExpiresAt());
        }
        Organization organization = organizations.findById(invitation.getOrganizationId()).orElseThrow(() -> new ResourceNotFoundException("Invitation"));
        String inviter = users.findById(invitation.getInvitedByUserId()).map(InvitationService::displayName).orElse("A Wishmas member");
        return new InvitationPreview(
                status,
                organization.getName(),
                organization.getDescription(),
                organization.getLogoUrl(),
                invitation.getType(),
                invitation.getMembershipRole(),
                inviter,
                mask(invitation.getInvitedEmail()),
                invitation.getExpiresAt());
    }

    @Transactional
    public InvitationAcceptance accept(String token, UUID userId) {
        limiter.hit("invitation:respond:user", userId.toString(), props.respondPerUserPerMinute(), Duration.ofMinutes(1));
        OrganizationInvitation invitation = lock(token);
        User user = requireRecipient(invitation, userId);
        Instant now = Instant.now(clock);
        requireUsable(invitation, now);

        Organization organization = organizations.findById(invitation.getOrganizationId()).orElseThrow(() -> new ResourceNotFoundException("Invitation"));
        access.requireWritable(organization);
        requireInviterStillAuthorized(invitation);

        Membership existing = memberships.findByOrganizationIdAndUserId(organization.getId(), user.getId()).orElse(null);
        if (existing == null) {
            memberships.saveAndFlush(new Membership(organization.getId(), user.getId(), invitation.getMembershipRole(), now));
        } else if (existing.getStatus() == MembershipStatus.LEFT) {
            existing.rejoin(invitation.getMembershipRole(), now);
            memberships.saveAndFlush(existing);
        } else if (existing.getStatus() == MembershipStatus.SUSPENDED) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Your membership of this organization is suspended. Contact an administrator.");
        } else {
            throw new ConflictException("You are already a member of this organization");
        }
        invitation.accept(user.getId(), now);
        invitations.save(invitation);
        return new InvitationAcceptance(organization.getId(), organization.getName(), invitation.getMembershipRole());
    }

    @Transactional
    public void decline(String token, UUID userId) {
        limiter.hit("invitation:respond:user", userId.toString(), props.respondPerUserPerMinute(), Duration.ofMinutes(1));
        OrganizationInvitation invitation = lock(token);
        requireRecipient(invitation, userId);
        requireUsable(invitation, Instant.now(clock));
        invitation.decline(Instant.now(clock));
        invitations.save(invitation);
    }

    // ------------------------------------------------------------------ rules

    /**
     * The signed-in, active, VERIFIED account whose address is the invited one. Verification matters:
     * without it anyone could register someone else's address and claim their invitation.
     */
    private User requireRecipient(OrganizationInvitation invitation, UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Authentication is required"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "This account cannot accept invitations");
        }
        if (!EmailAddresses.normalize(user.getEmail()).equals(invitation.getInvitedEmail())) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "This invitation was sent to a different email address. Sign in with the invited address.");
        }
        if (!user.isEmailVerified()) {
            throw new ApiException(ErrorCode.EMAIL_NOT_VERIFIED, "Verify your email address before accepting this invitation");
        }
        return user;
    }

    private static void requireUsable(OrganizationInvitation invitation, Instant now) {
        switch (invitation.effectiveStatus(now)) {
            case PENDING -> {}
            case ACCEPTED -> throw new ConflictException("This invitation has already been accepted");
            case DECLINED -> throw new ConflictException("This invitation was declined");
            case REVOKED -> throw new ConflictException("This invitation was revoked");
            case EXPIRED -> throw new ConflictException("This invitation has expired. Ask for a new one.");
        }
    }

    /** An invitation is only as strong as the person who sent it: if they lost the authority, it is void. */
    private void requireInviterStillAuthorized(OrganizationInvitation invitation) {
        MembershipRole required = invitation.getMembershipRole() == MembershipRole.ADMIN ? MembershipRole.OWNER : MembershipRole.ADMIN;
        boolean authorized = memberships
                .findByOrganizationIdAndUserId(invitation.getOrganizationId(), invitation.getInvitedByUserId())
                .filter(Membership::isActive)
                .map(m -> m.getRole().atLeast(required))
                .orElse(false);
        if (!authorized) {
            throw new BusinessRuleException("This invitation is no longer valid because the sender no longer has permission to invite. Ask for a new one.");
        }
    }

    private OrganizationInvitation find(String token) {
        if (token == null || !TOKEN_SHAPE.matcher(token).matches()) {
            throw new ResourceNotFoundException("Invitation");
        }
        return invitations.findByTokenHash(TokenGenerator.hash(token)).orElseThrow(() -> new ResourceNotFoundException("Invitation"));
    }

    private OrganizationInvitation lock(String token) {
        if (token == null || !TOKEN_SHAPE.matcher(token).matches()) {
            throw new ResourceNotFoundException("Invitation");
        }
        return invitations.lockByTokenHash(TokenGenerator.hash(token)).orElseThrow(() -> new ResourceNotFoundException("Invitation"));
    }

    /** {@code j***@example.com}: enough for the right person to recognise, not enough to harvest. */
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at < 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}

package com.wishmas.invitations;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.auth.TokenGenerator;
import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.RateLimitExceededException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.config.AuthProperties;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import com.wishmas.organizations.Organization;
import com.wishmas.organizations.OrganizationAccess;
import com.wishmas.organizations.OrganizationType;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Inviting people to an organization and managing the invitations: create (bulk, e-mail or link),
 * list, resend and revoke.
 *
 * <p>Authority rules (all enforced here, from the token's user, never from the request):
 * <ul>
 *   <li>OWNER may invite ADMINs and MEMBERs and manage every invitation;
 *   <li>ADMIN may invite MEMBERs only, and manage only invitations that grant MEMBER;
 *   <li>nobody can grant OWNER (also impossible in the database);
 *   <li>ordinary members cannot do anything here.
 * </ul>
 *
 * <p>Tokens: 256 random bits, only the SHA-256 hash is stored. The raw token leaves this class in
 * exactly two ways: inside the e-mail event, and, when the inviter asked for a link instead of an
 * e-mail, once in the response to that inviter.
 */
@Service
public class InvitationService {

    private static final Logger log = LoggerFactory.getLogger(InvitationService.class);
    private static final Set<String> STATUS_FILTERS = Set.of("ALL", "PENDING", "ACCEPTED", "DECLINED", "EXPIRED", "REVOKED");

    private final OrganizationAccess access;
    private final OrganizationInvitationRepository invitations;
    private final UserRepository users;
    private final MembershipRepository memberships;
    private final RateLimiter limiter;
    private final InvitationProperties props;
    private final String frontendBaseUrl;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;

    private final AuditLog audit;

    InvitationService(
            OrganizationAccess access,
            OrganizationInvitationRepository invitations,
            UserRepository users,
            MembershipRepository memberships,
            RateLimiter limiter,
            InvitationProperties props,
            AuthProperties authProperties,
            Clock clock,
            ApplicationEventPublisher events,
            PlatformTransactionManager transactionManager,
            AuditLog audit) {
        this.audit = audit;
        this.access = access;
        this.invitations = invitations;
        this.users = users;
        this.memberships = memberships;
        this.limiter = limiter;
        this.props = props;
        this.frontendBaseUrl = authProperties.frontendBaseUrl().replaceAll("/+$", "");
        this.clock = clock;
        this.events = events;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ create

    /**
     * Not transactional as a whole: each recipient is processed in its own transaction, so one
     * failure (duplicate, race, mail event) never undoes or hides the others.
     */
    public InvitationResult.Batch create(UUID organizationId, UUID actorId, CreateInvitationRequest request) {
        OrganizationAccess.Context context = access.withRole(organizationId, actorId, MembershipRole.ADMIN);
        access.requireWritable(context.organization());
        MembershipRole role = request.roleOrDefault();
        requireAssignable(context.role(), role);

        Set<String> emails = new LinkedHashSet<>();
        request.emails().forEach(email -> emails.add(EmailAddresses.normalize(email)));
        if (emails.size() > props.maxRecipientsPerRequest()) {
            throw new BusinessRuleException("You can invite at most " + props.maxRecipientsPerRequest() + " people at a time");
        }
        String inviterName = displayName(users.findById(actorId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Authentication is required")));
        Organization organization = context.organization();
        boolean emailed = request.emailInvitation();

        List<InvitationResult> results = new ArrayList<>();
        for (String email : emails) {
            results.add(createOne(organization, actorId, inviterName, email, role, request.message(), emailed));
        }
        int created = (int) results.stream().filter(r -> r.outcome() == InvitationResult.Outcome.CREATED).count();
        return new InvitationResult.Batch(results, created, results.size() - created);
    }

    private InvitationResult createOne(
            Organization organization, UUID actorId, String inviterName, String email, MembershipRole role, String note, boolean emailed) {
        try {
            limiter.hit("invitation:create:user", actorId.toString(), props.createPerUserPerHour(), Duration.ofHours(1));
        } catch (RateLimitExceededException ex) {
            return failure(email, InvitationResult.Outcome.RATE_LIMITED, "You are sending invitations too quickly. Try again later.");
        }
        try {
            return tx.execute(status -> doCreate(organization, actorId, inviterName, email, role, note, emailed));
        } catch (DataIntegrityViolationException ex) {
            return failure(email, InvitationResult.Outcome.ALREADY_INVITED, "A pending invitation for this address already exists.");
        } catch (RuntimeException ex) {
            log.error("Creating an invitation failed ({})", ex.getClass().getSimpleName());
            return failure(email, InvitationResult.Outcome.FAILED, "The invitation could not be created. Try again.");
        }
    }

    private InvitationResult doCreate(
            Organization organization, UUID actorId, String inviterName, String email, MembershipRole role, String note, boolean emailed) {
        Instant now = Instant.now(clock);
        UUID organizationId = organization.getId();
        // A lapsed PENDING row would otherwise block a fresh invitation via the one-pending index.
        invitations.expirePending(organizationId, List.of(email), now);

        User existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            Membership membership = memberships.findByOrganizationIdAndUserId(organizationId, existing.getId()).orElse(null);
            if (membership != null && membership.getStatus() != MembershipStatus.LEFT) {
                return failure(email, InvitationResult.Outcome.ALREADY_MEMBER, "This person is already a member.");
            }
        }
        if (invitations.existsByOrganizationIdAndInvitedEmailAndStatus(organizationId, email, InvitationStatus.PENDING)) {
            return failure(email, InvitationResult.Outcome.ALREADY_INVITED, "A pending invitation for this address already exists. Resend it instead.");
        }
        if (invitations.countByOrganizationIdAndStatus(organizationId, InvitationStatus.PENDING) >= props.maxPendingPerOrganization()) {
            return failure(email, InvitationResult.Outcome.PENDING_LIMIT_REACHED, "Too many pending invitations. Revoke some first.");
        }

        String rawToken = TokenGenerator.newToken();
        InvitationType type = organization.getType() == OrganizationType.PRIVATE_GROUP ? InvitationType.PRIVATE_GROUP : InvitationType.ORGANIZATION;
        OrganizationInvitation invitation = invitations.saveAndFlush(new OrganizationInvitation(
                organizationId, type, email, actorId, role, blankToNull(note), TokenGenerator.hash(rawToken), now.plus(props.ttl()), emailed, now));

        String link = link(rawToken);
        if (emailed) {
            events.publishEvent(message(invitation, organization, inviterName, link));
        }
        // No address and no token in the audit trail: the invitation id identifies it.
        audit.of(AuditAction.INVITATIONS_CREATED, actorId).target("INVITATION", invitation.getId()).organization(organizationId)
                .detail("role", role).detail("emailed", emailed).record();
        return new InvitationResult(email, InvitationResult.Outcome.CREATED, null, toResponse(invitation, inviterName, MembershipRole.OWNER, now), emailed ? null : link);
    }

    // ------------------------------------------------------------------ list

    @Transactional(readOnly = true)
    public PageResponse<InvitationResponse> list(
            UUID organizationId, UUID actorId, String status, String search, String order, int page, int size) {
        OrganizationAccess.Context context = access.withRole(organizationId, actorId, MembershipRole.ADMIN);
        String statusFilter = status == null || status.isBlank() ? "ALL" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STATUS_FILTERS.contains(statusFilter)) {
            throw new FieldValidationException("status", "must be one of " + STATUS_FILTERS);
        }
        Sort.Direction direction = "asc".equalsIgnoreCase(order) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(direction, "createdAt").and(Sort.by(direction, "id")));
        Instant now = Instant.now(clock);

        var result = invitations.search(organizationId, statusFilter, likePattern(search), now, pageable);
        Map<UUID, String> inviterNames = namesOf(result.getContent().stream().map(OrganizationInvitation::getInvitedByUserId).collect(Collectors.toSet()));
        return PageResponse.from(result, i -> toResponse(i, inviterNames.get(i.getInvitedByUserId()), context.role(), now));
    }

    // ------------------------------------------------------------------ resend

    /**
     * Issues a NEW token (the previous link stops working at once), restarts the expiry window and
     * sends again, or returns the new link when no e-mail is wanted. A cooldown and a per-user
     * hourly budget stop it being used to spam an address.
     */
    @Transactional
    public InvitationResult.Resent resend(UUID organizationId, UUID invitationId, UUID actorId, boolean sendEmail) {
        OrganizationAccess.Context context = access.withRole(organizationId, actorId, MembershipRole.ADMIN);
        access.requireWritable(context.organization());
        OrganizationInvitation invitation = lockManageable(organizationId, invitationId, context.role());
        Instant now = Instant.now(clock);
        if (!invitation.isUsable(now)) {
            throw new ConflictException("Only pending invitations can be resent (this one is " + invitation.effectiveStatus(now).name().toLowerCase() + "). Invite the person again instead.");
        }
        if (invitation.getLastSentAt() != null) {
            Instant next = invitation.getLastSentAt().plus(props.resendCooldown());
            if (next.isAfter(now)) {
                throw new RateLimitExceededException(Duration.between(now, next).toSeconds() + 1);
            }
        }
        limiter.hit("invitation:resend:user", actorId.toString(), props.resendPerUserPerHour(), Duration.ofHours(1));

        String rawToken = TokenGenerator.newToken();
        invitation.rotate(TokenGenerator.hash(rawToken), now.plus(props.ttl()), sendEmail, now);
        invitations.saveAndFlush(invitation);

        String link = link(rawToken);
        String inviterName = namesOf(Set.of(invitation.getInvitedByUserId())).get(invitation.getInvitedByUserId());
        if (sendEmail) {
            events.publishEvent(message(invitation, context.organization(), inviterName, link));
        }
        audit.of(AuditAction.INVITATION_RESENT, actorId).target("INVITATION", invitationId).organization(organizationId)
                .detail("emailed", sendEmail).record();
        return new InvitationResult.Resent(toResponse(invitation, inviterName, context.role(), now), sendEmail ? null : link);
    }

    // ------------------------------------------------------------------ revoke

    @Transactional
    public void revoke(UUID organizationId, UUID invitationId, UUID actorId) {
        OrganizationAccess.Context context = access.withRole(organizationId, actorId, MembershipRole.ADMIN);
        OrganizationInvitation invitation = lockManageable(organizationId, invitationId, context.role());
        if (!invitation.isPending()) {
            throw new ConflictException("Only pending invitations can be revoked (this one is " + invitation.getStatus().name().toLowerCase() + ")");
        }
        invitation.revoke(Instant.now(clock));
        invitations.save(invitation);
        audit.of(AuditAction.INVITATION_REVOKED, actorId).target("INVITATION", invitationId).organization(organizationId).record();
    }

    // ------------------------------------------------------------------ rules and helpers

    /** The invitation, locked, within this organization only (an id from another tenant is a 404), if the caller may manage it. */
    private OrganizationInvitation lockManageable(UUID organizationId, UUID invitationId, MembershipRole actorRole) {
        OrganizationInvitation invitation = invitations
                .lockByIdAndOrganizationId(invitationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation"));
        if (!canManage(actorRole, invitation.getMembershipRole())) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only the owner can manage invitations that grant the admin role");
        }
        return invitation;
    }

    static boolean canManage(MembershipRole actorRole, MembershipRole invitedRole) {
        return actorRole == MembershipRole.OWNER || (actorRole == MembershipRole.ADMIN && invitedRole == MembershipRole.MEMBER);
    }

    /** The highest role an inviter may hand out: the owner can grant ADMIN, admins only MEMBER, nobody OWNER. */
    static void requireAssignable(MembershipRole actorRole, MembershipRole requested) {
        if (requested == MembershipRole.OWNER) {
            if (actorRole != MembershipRole.OWNER) {
                throw new ApiException(ErrorCode.ACCESS_DENIED, "You cannot assign the owner role");
            }
            throw new BusinessRuleException("Ownership cannot be granted through an invitation");
        }
        if (requested == MembershipRole.ADMIN && actorRole != MembershipRole.OWNER) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only the owner can invite someone as an admin");
        }
    }

    private InvitationResponse toResponse(OrganizationInvitation i, String inviterName, MembershipRole viewerRole, Instant now) {
        return new InvitationResponse(
                i.getId(),
                i.getInvitedEmail(),
                i.getMembershipRole(),
                i.getType(),
                i.effectiveStatus(now),
                i.getDeliveryStatus(),
                inviterName,
                i.getCreatedAt(),
                i.getExpiresAt(),
                i.getLastSentAt(),
                i.getSendCount(),
                i.getAcceptedAt(),
                i.getDeclinedAt(),
                i.getRevokedAt(),
                i.isUsable(now) && canManage(viewerRole, i.getMembershipRole()));
    }

    private InvitationMessage message(OrganizationInvitation i, Organization organization, String inviterName, String link) {
        return new InvitationMessage(
                i.getId(), i.getSendCount(), i.getInvitedEmail(), organization.getName(), inviterName, i.getMembershipRole(), i.getPersonalMessage(), i.getExpiresAt(), link);
    }

    private String link(String rawToken) {
        return frontendBaseUrl + "/invitations/" + rawToken;
    }

    private Map<UUID, String> namesOf(Set<UUID> userIds) {
        return users.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, InvitationService::displayName, (a, b) -> a));
    }

    static String displayName(User user) {
        String name = user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getFullName();
        return name == null || name.isBlank() ? "A Wishmas member" : name;
    }

    private static InvitationResult failure(String email, InvitationResult.Outcome outcome, String message) {
        return new InvitationResult(email, outcome, message, null, null);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** {@code %text%} with LIKE wildcards in the input escaped ('!' is the escape character); empty when no search. */
    private static String likePattern(String search) {
        if (search == null || search.isBlank()) {
            return "";
        }
        String escaped = search.trim().toLowerCase(java.util.Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }

}

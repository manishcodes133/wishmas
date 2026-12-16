package com.wishmas.organizations;

import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditAction;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.memberships.Membership;
import com.wishmas.memberships.MembershipRepository;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.memberships.MembershipStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creating, listing, reading and editing organizations. Permission decisions live in {@link OrganizationAccess}. */
@Service
public class OrganizationService {

    /** Guards against one account mass-producing organizations. */
    static final int MAX_OWNED_ORGANIZATIONS = 25;

    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;
    private final OrganizationAccess access;
    private final Clock clock;

    private final AuditLog audit;

    public OrganizationService(
            OrganizationRepository organizations, MembershipRepository memberships, OrganizationAccess access, Clock clock, AuditLog audit) {
        this.audit = audit;
        this.organizations = organizations;
        this.memberships = memberships;
        this.access = access;
        this.clock = clock;
    }

    /**
     * Creates the organization and the creator's OWNER membership in ONE transaction. The owner is
     * always {@code userId} (taken from the access token); the request has no owner field. If either
     * insert fails, neither is kept, and the database additionally refuses to commit an organization
     * without an active owner.
     */
    @Transactional
    public OrganizationResponse create(UUID userId, CreateOrganizationRequest request) {
        if (memberships.countByUserIdAndRoleAndStatus(userId, MembershipRole.OWNER, MembershipStatus.ACTIVE)
                >= MAX_OWNED_ORGANIZATIONS) {
            throw new BusinessRuleException("You can own at most " + MAX_OWNED_ORGANIZATIONS + " organizations");
        }
        String name = request.name().trim();
        Organization organization = new Organization(
                name,
                Slugs.unique(name, organizations::existsBySlug),
                request.type(),
                request.visibility() != null ? request.visibility() : OrganizationVisibility.PRIVATE);
        organization.setDescription(blankToNull(request.description()));
        organization.setLogoUrl(blankToNull(request.logoUrl()));
        organization.setContactEmail(normalizeEmail(request.contactEmail()));
        organization.setWebsiteUrl(blankToNull(request.websiteUrl()));
        organizations.save(organization);

        Membership owner = memberships.save(new Membership(organization.getId(), userId, MembershipRole.OWNER, Instant.now(clock)));
        organizations.flush();
        memberships.flush();
        audit.of(AuditAction.ORGANIZATION_CREATED, userId).target("ORGANIZATION", organization.getId()).organization(organization.getId())
                .detail("type", organization.getType()).detail("visibility", organization.getVisibility()).record();
        return toResponse(new OrganizationAccess.Context(organization, owner));
    }

    /** The caller's ACTIVE memberships, newest information first by name. One query, no N+1. */
    @Transactional(readOnly = true)
    public List<OrganizationSummary> listMine(UUID userId) {
        return memberships.findActiveOrganizationRows(userId).stream().map(OrganizationSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public OrganizationResponse get(UUID organizationId, UUID userId) {
        return toResponse(access.viewer(organizationId, userId));
    }

    @Transactional
    public OrganizationResponse update(UUID organizationId, UUID userId, UpdateOrganizationRequest request) {
        OrganizationAccess.Context context = access.withRole(organizationId, userId, MembershipRole.ADMIN);
        Organization organization = context.organization();
        access.requireWritable(organization);

        boolean changesRestricted = request.type() != organization.getType() || request.visibility() != organization.getVisibility();
        if (changesRestricted && context.role() != MembershipRole.OWNER) {
            throw OrganizationAccess.denied("Only the owner can change the type or visibility");
        }

        organization.setName(request.name().trim());
        organization.setType(request.type());
        organization.setVisibility(request.visibility());
        organization.setDescription(blankToNull(request.description()));
        organization.setLogoUrl(blankToNull(request.logoUrl()));
        organization.setContactEmail(normalizeEmail(request.contactEmail()));
        organization.setWebsiteUrl(blankToNull(request.websiteUrl()));
        organizations.flush();
        return toResponse(context);
    }

    /** Owner only: archive (read-only) or restore. A suspended organization can only be lifted by moderation. */
    @Transactional
    public OrganizationResponse changeStatus(UUID organizationId, UUID userId, ChangeOrganizationStatusRequest request) {
        OrganizationAccess.Context context = access.withRole(organizationId, userId, MembershipRole.OWNER);
        Organization organization = context.organization();
        if (organization.getStatus() == OrganizationStatus.SUSPENDED) {
            throw new BusinessRuleException("This organization is suspended and can only be restored by Wishmas support");
        }
        if (request.status() == OrganizationStatus.SUSPENDED) {
            throw new BusinessRuleException("Organizations can be archived or restored, not suspended, by their owner");
        }
        OrganizationStatus previous = organization.getStatus();
        organization.setStatus(request.status());
        organizations.flush();
        if (previous != request.status()) {
            audit.of(request.status() == OrganizationStatus.ARCHIVED ? AuditAction.ORGANIZATION_ARCHIVED : AuditAction.ORGANIZATION_RESTORED, userId)
                    .target("ORGANIZATION", organizationId).organization(organizationId).record();
        }
        return toResponse(context);
    }

    /** Builds the response for one caller; members-only fields are blanked for everyone else. */
    OrganizationResponse toResponse(OrganizationAccess.Context context) {
        Organization organization = context.organization();
        boolean member = context.isActiveMember();
        UUID ownerId = member
                ? memberships.findByOrganizationIdAndRole(organization.getId(), MembershipRole.OWNER)
                        .map(Membership::getUserId)
                        .orElse(null)
                : null;
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getSlug(),
                organization.getDescription(),
                organization.getType(),
                organization.getLogoUrl(),
                member ? organization.getContactEmail() : null,
                organization.getWebsiteUrl(),
                organization.getVisibility(),
                organization.getStatus(),
                ownerId,
                memberships.countByOrganizationIdAndStatus(organization.getId(), MembershipStatus.ACTIVE),
                context.role(),
                context.membership() != null ? context.membership().getStatus() : null,
                access.permissionsFor(context),
                organization.getCreatedAt(),
                organization.getUpdatedAt());
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeEmail(String value) {
        String trimmed = blankToNull(value);
        return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
    }
}

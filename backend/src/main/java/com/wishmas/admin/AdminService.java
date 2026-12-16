package com.wishmas.admin;

import com.wishmas.admin.AdminDtos.EventRow;
import com.wishmas.admin.AdminDtos.OrganizationRow;
import com.wishmas.admin.AdminDtos.Overview;
import com.wishmas.admin.AdminDtos.UserRow;
import com.wishmas.audit.AuditAction;
import com.wishmas.audit.AuditLog;
import com.wishmas.auth.RefreshTokenService;
import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.events.Event;
import com.wishmas.events.EventLifecycle;
import com.wishmas.events.EventRepository;
import com.wishmas.moderation.ModerationQueries;
import com.wishmas.security.PlatformAccess;
import com.wishmas.users.PlatformRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Platform administration: separate from organization roles and authorized against the platform
 * role stored in the database on every call. Every change is written to the audit log in the same
 * transaction.
 */
@Service
public class AdminService {

    private static final Set<String> USER_STATUSES = Set.of("ACTIVE", "SUSPENDED", "DISABLED");
    private static final Set<String> ORG_STATUSES = Set.of("ACTIVE", "ARCHIVED", "SUSPENDED");
    private static final Set<String> EVENT_STATUSES = Set.of(
            "DRAFT", "UPCOMING", "REGISTRATION_OPEN", "REGISTRATION_CLOSED", "MATCHING", "ACTIVE", "REVEAL_PENDING", "COMPLETED", "CANCELLED");

    private final PlatformAccess platform;
    private final AdminStore store;
    private final AuditLog audit;
    private final RefreshTokenService sessions;
    private final EventRepository events;
    private final EventLifecycle lifecycle;
    private final AccountSuspension suspension;
    private final Clock clock;

    AdminService(
            PlatformAccess platform,
            AdminStore store,
            AuditLog audit,
            RefreshTokenService sessions,
            EventRepository events,
            EventLifecycle lifecycle,
            AccountSuspension suspension,
            Clock clock) {
        this.platform = platform;
        this.store = store;
        this.audit = audit;
        this.sessions = sessions;
        this.events = events;
        this.lifecycle = lifecycle;
        this.suspension = suspension;
        this.clock = clock;
    }

    /** Operational overview: counts only. Moderators see it too (it holds no personal data). */
    @Transactional(readOnly = true)
    public Overview overview(UUID actorId) {
        PlatformRole role = platform.requireStaff(actorId);
        var weekAgo = Instant.now(clock).minus(Duration.ofDays(7)).atOffset(ZoneOffset.UTC);
        var dayAgo = Instant.now(clock).minus(Duration.ofDays(1)).atOffset(ZoneOffset.UTC);
        return new Overview(
                store.count("select count(*) from organizations"),
                store.count("select count(*) from organizations where status = 'SUSPENDED'"),
                store.count("select count(*) from users"),
                store.count("select count(*) from users where status = 'SUSPENDED'"),
                store.count("select count(*) from users where platform_role <> 'USER'"),
                store.count("select count(*) from events"),
                store.count("select count(*) from events where status in ('REGISTRATION_OPEN', 'REGISTRATION_CLOSED', 'MATCHING', 'ACTIVE', 'REVEAL_PENDING')"),
                store.count(ModerationQueries.OPEN_COUNT),
                store.count("select count(*) from users where created_at >= ?", weekAgo),
                store.count("select count(*) from events where created_at >= ?", weekAgo),
                store.count("select count(*) from notification_deliveries where status = 'FAILED' and updated_at >= ?", dayAgo),
                role);
    }

    // ------------------------------------------------------------------ users

    @Transactional(readOnly = true)
    public PageResponse<UserRow> users(UUID actorId, String query, String role, String status, int page, int size) {
        platform.requireAdmin(actorId);
        return store.users(clean(query), oneOf("role", role, Set.of("USER", "PLATFORM_MODERATOR", "PLATFORM_ADMIN")), oneOf("status", status, USER_STATUSES),
                Math.max(0, page), clamp(size));
    }

    @Transactional
    public UserRow suspendUser(UUID actorId, UUID userId, String reason) {
        suspension.suspend(actorId, userId, reason, "USER_MANAGEMENT");
        return store.user(userId).orElseThrow();
    }

    @Transactional
    public UserRow reinstateUser(UUID actorId, UUID userId, String reason) {
        platform.requireAdmin(actorId);
        UserRow target = store.user(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
        if (!store.reinstateUser(userId)) {
            throw new ConflictException("Only suspended accounts can be reinstated (this one is " + target.status().toLowerCase(Locale.ROOT) + ")");
        }
        audit.of(AuditAction.USER_REINSTATED, actorId).target("USER", userId).detail("reason", reason.strip()).record();
        return store.user(userId).orElseThrow();
    }

    @Transactional
    public UserRow changeRole(UUID actorId, UUID userId, PlatformRole role) {
        platform.requireAdmin(actorId);
        if (actorId.equals(userId)) {
            throw new BusinessRuleException("You can't change your own platform role");
        }
        store.lockActiveAdmins();
        UserRow target = store.user(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
        if (target.role() == role) {
            return target;
        }
        if (!"ACTIVE".equals(target.status()) && role != PlatformRole.USER) {
            throw new BusinessRuleException("Only active accounts can be given a platform role");
        }
        if (role.isStaff() && !target.emailVerified()) {
            throw new BusinessRuleException("The account must have a verified e-mail address before it gets a platform role");
        }
        store.setRole(userId, role);
        sessions.revokeAllSessions(userId); // the new role is in the next access token they get after signing in again
        audit.of(AuditAction.PLATFORM_ROLE_CHANGED, actorId).target("USER", userId).detail("from", target.role()).detail("to", role).record();
        return store.user(userId).orElseThrow();
    }

    // ------------------------------------------------------------------ organizations

    @Transactional(readOnly = true)
    public PageResponse<OrganizationRow> organizations(UUID actorId, String query, String status, int page, int size) {
        platform.requireAdmin(actorId);
        return store.organizations(clean(query), oneOf("status", status, ORG_STATUSES), Math.max(0, page), clamp(size));
    }

    /** Suspended organizations are read-only for everyone; their owner cannot lift it. */
    @Transactional
    public OrganizationRow suspendOrganization(UUID actorId, UUID organizationId, String reason) {
        platform.requireAdmin(actorId);
        store.organization(organizationId).orElseThrow(() -> new ResourceNotFoundException("Organization"));
        String why = reason.strip();
        if (!store.suspendOrganization(organizationId, why, Instant.now(clock))) {
            throw new ConflictException("This organization is already suspended");
        }
        audit.of(AuditAction.ORGANIZATION_SUSPENDED, actorId).target("ORGANIZATION", organizationId).organization(organizationId)
                .detail("reason", why).record();
        return store.organization(organizationId).orElseThrow();
    }

    @Transactional
    public OrganizationRow unsuspendOrganization(UUID actorId, UUID organizationId, String reason) {
        platform.requireAdmin(actorId);
        store.organization(organizationId).orElseThrow(() -> new ResourceNotFoundException("Organization"));
        if (!store.unsuspendOrganization(organizationId)) {
            throw new ConflictException("This organization is not suspended");
        }
        audit.of(AuditAction.ORGANIZATION_UNSUSPENDED, actorId).target("ORGANIZATION", organizationId).organization(organizationId)
                .detail("reason", reason.strip()).record();
        return store.organization(organizationId).orElseThrow();
    }

    // ------------------------------------------------------------------ events

    @Transactional(readOnly = true)
    public PageResponse<EventRow> events(UUID actorId, String query, String status, int page, int size) {
        platform.requireAdmin(actorId);
        return store.events(clean(query), oneOf("status", status, EVENT_STATUSES), Math.max(0, page), clamp(size));
    }

    /** Cancels an event (for example one used for abuse). History, matching and content are kept. */
    @Transactional
    public void cancelEvent(UUID actorId, UUID eventId, String reason) {
        platform.requireAdmin(actorId);
        Event event = events.lockById(eventId).orElseThrow(() -> new ResourceNotFoundException("Event"));
        String why = reason.strip();
        lifecycle.cancelByPlatform(event, actorId, why);
        audit.of(AuditAction.EVENT_CANCELLED_BY_PLATFORM, actorId).target("EVENT", eventId).organization(event.getOrganizationId())
                .event(eventId).detail("reason", why).record();
    }

    // ------------------------------------------------------------------ helpers

    private static String clean(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String q = query.strip();
        return q.length() > 100 ? q.substring(0, 100) : q;
    }

    private static String oneOf(String field, String value, Set<String> allowed) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!allowed.contains(value)) {
            throw new FieldValidationException(field, "is not a valid value");
        }
        return value;
    }

    private static int clamp(int size) {
        return Math.min(Math.max(size, 1), 100);
    }
}

package com.wishmas.admin;

import com.wishmas.audit.AuditAction;
import com.wishmas.audit.AuditLog;
import com.wishmas.auth.RefreshTokenService;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.security.PlatformAccess;
import com.wishmas.users.PlatformRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suspends an account: platform admins only, never yourself, never another platform admin.
 * Revokes every refresh token; access tokens are rejected per request by the active-account check.
 * Used by user management and by moderation (suspending a reported author without revealing them).
 */
@Component
public class AccountSuspension {

    private final PlatformAccess platform;
    private final AdminStore store;
    private final RefreshTokenService sessions;
    private final AuditLog audit;
    private final Clock clock;

    AccountSuspension(PlatformAccess platform, AdminStore store, RefreshTokenService sessions, AuditLog audit, Clock clock) {
        this.platform = platform;
        this.store = store;
        this.sessions = sessions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void suspend(UUID actorId, UUID userId, String reason, String context) {
        platform.requireAdmin(actorId);
        if (actorId.equals(userId)) {
            throw new BusinessRuleException("You can't suspend your own account");
        }
        AdminDtos.UserRow target = store.user(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
        if (target.role() == PlatformRole.PLATFORM_ADMIN) {
            throw new BusinessRuleException("Remove the platform admin role before suspending this account");
        }
        String why = reason.strip();
        if (!store.suspendUser(userId, actorId, why, Instant.now(clock))) {
            throw new ConflictException("Only active accounts can be suspended (this one is " + target.status().toLowerCase(Locale.ROOT) + ")");
        }
        sessions.revokeAllSessions(userId);
        audit.of(AuditAction.USER_SUSPENDED, actorId).target("USER", userId).detail("reason", why).detail("context", context).record();
    }
}

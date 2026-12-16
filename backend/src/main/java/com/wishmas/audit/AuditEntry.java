package com.wishmas.audit;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** One audit row as shown to platform staff. */
public record AuditEntry(
        UUID id,
        Instant occurredAt,
        String scope,
        String action,
        UUID actorUserId,
        String actorName,
        String targetType,
        UUID targetId,
        UUID organizationId,
        String organizationName,
        UUID eventId,
        Map<String, Object> details) {}

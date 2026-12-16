package com.wishmas.audit;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the append-only audit trail, inside the caller's transaction: if the action rolls back,
 * so does its audit row, and an action is never committed without one.
 *
 * <p>{@code details} is allow-listed by type: strings (clipped to 200 characters), numbers,
 * booleans and UUIDs only. Callers must never pass passwords, tokens, e-mail addresses, message
 * contents or assignment pairs.
 */
@Component
public class AuditLog {

    private static final int MAX_TEXT = 200;

    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock clock;

    AuditLog(JdbcTemplate jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    /** Fluent entry: {@code audit.of(ACTION, actor).target("EVENT", id).event(id).detail("k", v).record()}. */
    public Entry of(AuditAction action, UUID actorId) {
        return new Entry(action, actorId);
    }

    public final class Entry {
        private final AuditAction action;
        private final UUID actorId;
        private String targetType;
        private UUID targetId;
        private UUID organizationId;
        private UUID eventId;
        private final Map<String, Object> details = new LinkedHashMap<>();

        private Entry(AuditAction action, UUID actorId) {
            this.action = action;
            this.actorId = actorId;
        }

        public Entry target(String type, UUID id) {
            this.targetType = type;
            this.targetId = id;
            return this;
        }

        public Entry organization(UUID id) {
            this.organizationId = id;
            return this;
        }

        public Entry event(UUID id) {
            this.eventId = id;
            return this;
        }

        public Entry detail(String key, Object value) {
            if (value == null) {
                return this;
            }
            Object safe = switch (value) {
                case Number n -> n;
                case Boolean b -> b;
                case UUID u -> u.toString();
                case Enum<?> e -> e.name();
                default -> clip(value.toString());
            };
            details.put(key, safe);
            return this;
        }

        /** Must run inside the action's transaction. */
        public void record() {
            write(this);
        }
    }

    private void write(Entry e) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Audit entries must be written inside the audited action's transaction");
        }
        jdbc.update("""
                insert into audit_log (id, occurred_at, scope, action, actor_user_id, target_type, target_id, organization_id, event_id, details)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, cast(? as jsonb))
                """,
                UUID.randomUUID(), Instant.now(clock).atOffset(ZoneOffset.UTC), e.action.scope().name(), e.action.name(), e.actorId,
                e.targetType, e.targetId, e.organizationId, e.eventId, json.writeValueAsString(e.details));
    }

    private static String clip(String s) {
        String flat = s.replaceAll("\\p{Cntrl}", " ").strip();
        return flat.length() > MAX_TEXT ? flat.substring(0, MAX_TEXT) + "…" : flat;
    }
}

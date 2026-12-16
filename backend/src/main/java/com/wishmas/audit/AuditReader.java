package com.wishmas.audit;

import com.wishmas.common.api.PageResponse;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Read side of the audit log. Callers authorize (platform admins, or staff for one moderation case). */
@Component
public class AuditReader {

    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};
    private static final String SELECT = """
            select a.id, a.occurred_at, a.scope, a.action, a.actor_user_id,
                   coalesce(nullif(btrim(u.display_name), ''), nullif(btrim(u.full_name), '')) as actor_name,
                   a.target_type, a.target_id, a.organization_id, o.name as organization_name, a.event_id, a.details::text as details
            from audit_log a
            left join users u on u.id = a.actor_user_id
            left join organizations o on o.id = a.organization_id
            """;

    public record Filter(String action, String scope, UUID actorId, UUID organizationId, UUID targetId, Instant from, Instant to) {}

    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final RowMapper<AuditEntry> mapper;

    AuditReader(JdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
        this.mapper = (rs, i) -> new AuditEntry(
                rs.getObject("id", UUID.class),
                rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                rs.getString("scope"),
                rs.getString("action"),
                rs.getObject("actor_user_id", UUID.class),
                rs.getString("actor_name"),
                rs.getString("target_type"),
                rs.getObject("target_id", UUID.class),
                rs.getObject("organization_id", UUID.class),
                rs.getString("organization_name"),
                rs.getObject("event_id", UUID.class),
                this.json.readValue(rs.getString("details"), MAP));
    }

    public PageResponse<AuditEntry> search(Filter f, int page, int size) {
        StringBuilder where = new StringBuilder(" where true");
        List<Object> args = new ArrayList<>();
        if (f.action() != null) {
            where.append(" and a.action = ?");
            args.add(f.action());
        }
        if (f.scope() != null) {
            where.append(" and a.scope = ?");
            args.add(f.scope());
        }
        if (f.actorId() != null) {
            where.append(" and a.actor_user_id = ?");
            args.add(f.actorId());
        }
        if (f.organizationId() != null) {
            where.append(" and a.organization_id = ?");
            args.add(f.organizationId());
        }
        if (f.targetId() != null) {
            where.append(" and a.target_id = ?");
            args.add(f.targetId());
        }
        if (f.from() != null) {
            where.append(" and a.occurred_at >= ?");
            args.add(f.from().atOffset(ZoneOffset.UTC));
        }
        if (f.to() != null) {
            where.append(" and a.occurred_at < ?");
            args.add(f.to().atOffset(ZoneOffset.UTC));
        }
        Long total = jdbc.queryForObject("select count(*) from audit_log a" + where, Long.class, args.toArray());
        long count = total == null ? 0 : total;
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        List<AuditEntry> items = jdbc.query(SELECT + where + " order by a.occurred_at desc, a.id limit ? offset ?", mapper, pageArgs.toArray());
        int pages = (int) ((count + size - 1) / size);
        return new PageResponse<>(items, page, size, count, pages, (long) (page + 1) * size < count);
    }

    public List<AuditEntry> forTarget(String targetType, UUID targetId) {
        return jdbc.query(SELECT + " where a.target_type = ? and a.target_id = ? order by a.occurred_at, a.id", mapper, targetType, targetId);
    }
}

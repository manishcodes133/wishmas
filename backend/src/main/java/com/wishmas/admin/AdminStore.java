package com.wishmas.admin;

import com.wishmas.admin.AdminDtos.EventRow;
import com.wishmas.admin.AdminDtos.OrganizationRow;
import com.wishmas.admin.AdminDtos.UserRow;
import com.wishmas.common.api.PageResponse;
import com.wishmas.users.PlatformRole;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Read models and guarded updates for platform administration. */
@Repository
class AdminStore {

    static final String NAME = "coalesce(nullif(btrim(u.display_name), ''), nullif(btrim(u.full_name), ''), 'A user')";

    private final JdbcTemplate jdbc;

    AdminStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------------ users

    PageResponse<UserRow> users(String query, String role, String status, int page, int size) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" where true");
        if (query != null) {
            where.append(" and (u.email like ? or lower(u.full_name) like ? or lower(coalesce(u.display_name, '')) like ?)");
            String like = "%" + escapeLike(query.toLowerCase()) + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (role != null) {
            where.append(" and u.platform_role = ?");
            args.add(role);
        }
        if (status != null) {
            where.append(" and u.status = ?");
            args.add(status);
        }
        long total = count("select count(*) from users u" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        List<UserRow> rows = jdbc.query("""
                select u.id, u.email, %s as name, u.platform_role, u.status, u.email_verified_at is not null as verified, u.created_at,
                       (select count(*) from memberships m where m.user_id = u.id and m.status <> 'LEFT') as orgs,
                       u.suspended_at, u.suspension_reason
                from users u %s
                order by u.created_at desc, u.id
                limit ? offset ?
                """.formatted(NAME, where), USER, pageArgs.toArray());
        return page(rows, page, size, total);
    }

    Optional<UserRow> user(UUID id) {
        return jdbc.query("""
                select u.id, u.email, %s as name, u.platform_role, u.status, u.email_verified_at is not null as verified, u.created_at,
                       (select count(*) from memberships m where m.user_id = u.id and m.status <> 'LEFT') as orgs,
                       u.suspended_at, u.suspension_reason
                from users u where u.id = ?
                """.formatted(NAME), USER, id).stream().findFirst();
    }

    boolean suspendUser(UUID id, UUID adminId, String reason, Instant at) {
        return jdbc.update("""
                update users set status = 'SUSPENDED', suspended_at = ?, suspended_by = ?, suspension_reason = ?, version = version + 1
                where id = ? and status = 'ACTIVE'
                """, odt(at), adminId, reason, id) == 1;
    }

    boolean reinstateUser(UUID id) {
        return jdbc.update("""
                update users set status = 'ACTIVE', suspended_at = null, suspended_by = null, suspension_reason = null, version = version + 1
                where id = ? and status = 'SUSPENDED'
                """, id) == 1;
    }

    void setRole(UUID id, PlatformRole role) {
        jdbc.update("update users set platform_role = ?, version = version + 1 where id = ?", role.name(), id);
    }

    /** Locks every active platform admin row, so two admins cannot demote each other at once. */
    long lockActiveAdmins() {
        return jdbc.queryForList("select id from users where platform_role = 'PLATFORM_ADMIN' and status = 'ACTIVE' for update", UUID.class).size();
    }

    // ------------------------------------------------------------------ organizations

    PageResponse<OrganizationRow> organizations(String query, String status, int page, int size) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" where true");
        if (query != null) {
            where.append(" and (lower(o.name) like ? or o.slug like ?)");
            String like = "%" + escapeLike(query.toLowerCase()) + "%";
            args.add(like);
            args.add(like);
        }
        if (status != null) {
            where.append(" and o.status = ?");
            args.add(status);
        }
        long total = count("select count(*) from organizations o" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        return page(jdbc.query(ORGANIZATION_SELECT + where + " order by o.created_at desc, o.id limit ? offset ?", ORGANIZATION, pageArgs.toArray()),
                page, size, total);
    }

    Optional<OrganizationRow> organization(UUID id) {
        return jdbc.query(ORGANIZATION_SELECT + " where o.id = ?", ORGANIZATION, id).stream().findFirst();
    }

    boolean suspendOrganization(UUID id, String reason, Instant at) {
        return jdbc.update("""
                update organizations set status = 'SUSPENDED', suspended_at = ?, suspension_reason = ?, version = version + 1
                where id = ? and status <> 'SUSPENDED'
                """, odt(at), reason, id) == 1;
    }

    boolean unsuspendOrganization(UUID id) {
        return jdbc.update("""
                update organizations set status = 'ACTIVE', suspended_at = null, suspension_reason = null, version = version + 1
                where id = ? and status = 'SUSPENDED'
                """, id) == 1;
    }

    private static final String ORGANIZATION_SELECT = """
            select o.id, o.name, o.slug, o.type, o.status, o.created_at, o.suspended_at, o.suspension_reason,
                   (select %s from memberships m join users u on u.id = m.user_id
                    where m.organization_id = o.id and m.role = 'OWNER' and m.status = 'ACTIVE' limit 1) as owner_name,
                   (select count(*) from memberships m where m.organization_id = o.id and m.status = 'ACTIVE') as members,
                   (select count(*) from events e where e.organization_id = o.id) as events
            from organizations o
            """.formatted(NAME);

    // ------------------------------------------------------------------ events

    PageResponse<EventRow> events(String query, String status, int page, int size) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" where true");
        if (query != null) {
            where.append(" and (lower(e.name) like ? or lower(o.name) like ?)");
            String like = "%" + escapeLike(query.toLowerCase()) + "%";
            args.add(like);
            args.add(like);
        }
        if (status != null) {
            where.append(" and e.status = ?");
            args.add(status);
        }
        long total = count("select count(*) from events e join organizations o on o.id = e.organization_id" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        List<EventRow> rows = jdbc.query("""
                select e.id, e.name, e.organization_id, o.name as org_name, e.status, e.event_type, e.created_at, e.reveal_scheduled_at,
                       (select count(*) from event_participants p where p.event_id = e.id and p.status = 'APPROVED') as participants
                from events e join organizations o on o.id = e.organization_id
                """ + where + " order by e.created_at desc, e.id limit ? offset ?", (rs, i) -> new EventRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        rs.getObject("organization_id", UUID.class),
                        rs.getString("org_name"),
                        rs.getString("status"),
                        rs.getString("event_type"),
                        rs.getInt("participants"),
                        instant(rs, "created_at"),
                        instant(rs, "reveal_scheduled_at")), pageArgs.toArray());
        return page(rows, page, size, total);
    }

    // ------------------------------------------------------------------ mapping

    private static final RowMapper<UserRow> USER = (rs, i) -> new UserRow(
            rs.getObject("id", UUID.class),
            rs.getString("email"),
            rs.getString("name"),
            PlatformRole.valueOf(rs.getString("platform_role")),
            rs.getString("status"),
            rs.getBoolean("verified"),
            instant(rs, "created_at"),
            rs.getInt("orgs"),
            instant(rs, "suspended_at"),
            rs.getString("suspension_reason"));

    private static final RowMapper<OrganizationRow> ORGANIZATION = (rs, i) -> new OrganizationRow(
            rs.getObject("id", UUID.class),
            rs.getString("name"),
            rs.getString("slug"),
            rs.getString("type"),
            rs.getString("status"),
            rs.getString("owner_name"),
            rs.getInt("members"),
            rs.getInt("events"),
            instant(rs, "created_at"),
            instant(rs, "suspended_at"),
            rs.getString("suspension_reason"));

    static <T> PageResponse<T> page(List<T> items, int page, int size, long total) {
        int pages = (int) ((total + size - 1) / size);
        return new PageResponse<>(items, page, size, total, pages, (long) (page + 1) * size < total);
    }

    static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    static OffsetDateTime odt(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}

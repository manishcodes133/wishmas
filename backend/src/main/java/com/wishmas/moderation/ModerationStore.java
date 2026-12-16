package com.wishmas.moderation;

import com.wishmas.common.api.PageResponse;
import com.wishmas.moderation.ModerationDtos.Source;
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

@Repository
class ModerationStore {

    record Row(
            Source source,
            UUID id,
            String reason,
            String details,
            Instant createdAt,
            UUID reporterId,
            String reporterName,
            String reporterStatus,
            UUID eventId,
            String eventName,
            UUID organizationId,
            String organizationName,
            UUID subjectId,
            String subjectName,
            String subjectStatus,
            String localStatus,
            String reviewStatus,
            String resolution,
            UUID assigneeId,
            String assigneeName,
            int notes) {}

    record NoteRow(UUID id, UUID authorId, String authorName, String body, Instant createdAt) {}

    record Content(String title, String body, Instant createdAt, boolean hidden) {}

    private static String name(String alias) {
        return "coalesce(nullif(btrim(%1$s.display_name), ''), nullif(btrim(%1$s.full_name), ''))".formatted(alias);
    }

    private static final String SELECT = """
            select q.source, q.id, q.reason, q.details, q.created_at, q.reporter_user_id, %s as reporter_name, ru.status as reporter_status,
                   q.event_id, e.name as event_name, q.organization_id, o.name as organization_name,
                   q.subject_user_id, %s as subject_name, su.status as subject_status, q.local_status,
                   coalesce(v.status, 'OPEN') as review_status, v.resolution, v.assigned_to, %s as assignee_name,
                   (select count(*) from moderation_notes n where n.source = q.source and n.report_id = q.id) as notes
            from (%s) q
            left join moderation_reviews v on v.source = q.source and v.report_id = q.id
            left join users ru on ru.id = q.reporter_user_id
            left join users su on su.id = q.subject_user_id
            left join users au on au.id = v.assigned_to
            left join organizations o on o.id = q.organization_id
            left join events e on e.id = q.event_id
            """.formatted(name("ru"), name("su"), name("au"), ModerationQueries.REPORTS);

    private static final RowMapper<Row> ROW = (rs, i) -> new Row(
            Source.valueOf(rs.getString("source")),
            rs.getObject("id", UUID.class),
            rs.getString("reason"),
            rs.getString("details"),
            instant(rs, "created_at"),
            rs.getObject("reporter_user_id", UUID.class),
            rs.getString("reporter_name"),
            rs.getString("reporter_status"),
            rs.getObject("event_id", UUID.class),
            rs.getString("event_name"),
            rs.getObject("organization_id", UUID.class),
            rs.getString("organization_name"),
            rs.getObject("subject_user_id", UUID.class),
            rs.getString("subject_name"),
            rs.getString("subject_status"),
            rs.getString("local_status"),
            rs.getString("review_status"),
            rs.getString("resolution"),
            rs.getObject("assigned_to", UUID.class),
            rs.getString("assignee_name"),
            rs.getInt("notes"));

    private final JdbcTemplate jdbc;

    ModerationStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    PageResponse<Row> queue(List<String> statuses, String source, int page, int size) {
        StringBuilder where = new StringBuilder(" where coalesce(v.status, 'OPEN') in (")
                .append(String.join(", ", statuses.stream().map(s -> "?").toList())).append(")");
        List<Object> args = new ArrayList<>(statuses);
        if (source != null) {
            where.append(" and q.source = ?");
            args.add(source);
        }
        Long total = jdbc.queryForObject("select count(*) from (" + ModerationQueries.REPORTS
                + ") q left join moderation_reviews v on v.source = q.source and v.report_id = q.id" + where, Long.class, args.toArray());
        long count = total == null ? 0 : total;
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        List<Row> rows = jdbc.query(SELECT + where + " order by q.created_at desc, q.id limit ? offset ?", ROW, pageArgs.toArray());
        int pages = (int) ((count + size - 1) / size);
        return new PageResponse<>(rows, page, size, count, pages, (long) (page + 1) * size < count);
    }

    Optional<Row> find(Source source, UUID id) {
        return jdbc.query(SELECT + " where q.source = ? and q.id = ?", ROW, source.name(), id).stream().findFirst();
    }

    void saveReview(Source source, UUID id, String status, String resolution, UUID assignee, UUID actor, Instant at) {
        jdbc.update("""
                insert into moderation_reviews (source, report_id, status, resolution, assigned_to, updated_by, updated_at)
                values (?, ?, ?, ?, ?, ?, ?)
                on conflict (source, report_id) do update set status = excluded.status, resolution = excluded.resolution,
                    assigned_to = excluded.assigned_to, updated_by = excluded.updated_by, updated_at = excluded.updated_at
                """, source.name(), id, status, resolution, assignee, actor, odt(at));
    }

    List<NoteRow> notes(Source source, UUID id) {
        return jdbc.query("""
                select n.id, n.author_id, %s as author_name, n.body, n.created_at
                from moderation_notes n left join users u on u.id = n.author_id
                where n.source = ? and n.report_id = ? order by n.created_at, n.id
                """.formatted(name("u")), (rs, i) -> new NoteRow(
                        rs.getObject("id", UUID.class),
                        rs.getObject("author_id", UUID.class),
                        rs.getString("author_name"),
                        rs.getString("body"),
                        instant(rs, "created_at")), source.name(), id);
    }

    void addNote(Source source, UUID id, UUID author, String body, Instant at) {
        jdbc.update("insert into moderation_notes (id, source, report_id, author_id, body, created_at) values (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), source.name(), id, author, body, odt(at));
    }

    /** The reported item's text. Only called after a justification has been recorded. */
    Optional<Content> content(Source source, UUID reportId) {
        String sql = switch (source) {
            case CHAT_MESSAGE -> """
                    select null as title, m.body, m.created_at, false as hidden
                    from chat_message_reports r join chat_messages m on m.id = r.message_id where r.id = ?
                    """;
            case WALL_POST -> """
                    select p.title, p.body, p.created_at, p.status = 'HIDDEN' as hidden
                    from wall_reports r join wall_posts p on p.id = r.post_id where r.id = ?
                    """;
            case WALL_COMMENT -> """
                    select null as title, c.body, c.created_at, c.status = 'HIDDEN' as hidden
                    from wall_reports r join wall_comments c on c.id = r.comment_id where r.id = ?
                    """;
            case USER -> null;
        };
        if (sql == null) {
            return Optional.empty();
        }
        return jdbc.query(sql, (rs, i) -> new Content(rs.getString("title"), rs.getString("body"), instant(rs, "created_at"),
                rs.getBoolean("hidden")), reportId).stream().findFirst();
    }

    /** The author of the reported item (chat sender, possibly anonymous wall author). Restricted. */
    Optional<UUID> author(Source source, UUID reportId) {
        String sql = switch (source) {
            case CHAT_MESSAGE -> "select m.sender_user_id from chat_message_reports r join chat_messages m on m.id = r.message_id where r.id = ?";
            case WALL_POST -> "select p.author_user_id from wall_reports r join wall_posts p on p.id = r.post_id where r.id = ?";
            case WALL_COMMENT -> "select c.author_user_id from wall_reports r join wall_comments c on c.id = r.comment_id where r.id = ?";
            case USER -> "select reported_user_id from user_reports where id = ?";
        };
        return jdbc.queryForList(sql, UUID.class, reportId).stream().findFirst();
    }

    Optional<String> userName(UUID userId) {
        return jdbc.queryForList("select %s from users u where u.id = ?".formatted(name("u")), String.class, userId).stream().findFirst();
    }

    /** Hides reported wall content. Returns false if it was already hidden (or is not wall content). */
    boolean hide(Source source, UUID reportId, UUID actor, Instant at) {
        String sql = switch (source) {
            case WALL_POST -> """
                    update wall_posts set status = 'HIDDEN', moderated_at = ?, moderated_by = ?
                    where id = (select post_id from wall_reports where id = ?) and status = 'VISIBLE'
                    """;
            case WALL_COMMENT -> """
                    update wall_comments set status = 'HIDDEN', moderated_at = ?, moderated_by = ?
                    where id = (select comment_id from wall_reports where id = ?) and status = 'VISIBLE'
                    """;
            default -> null;
        };
        return sql != null && jdbc.update(sql, odt(at), actor, reportId) == 1;
    }

    // ------------------------------------------------------------------ user reports

    boolean sharesOrganization(UUID organizationId, UUID reporterId, UUID reportedId) {
        Boolean ok = jdbc.queryForObject("""
                select exists (select 1 from memberships a where a.organization_id = ? and a.user_id = ? and a.status = 'ACTIVE')
                   and exists (select 1 from memberships b where b.organization_id = ? and b.user_id = ? and b.status <> 'LEFT')
                """, Boolean.class, organizationId, reporterId, organizationId, reportedId);
        return Boolean.TRUE.equals(ok);
    }

    boolean hasOpenReport(UUID reporterId, UUID reportedId) {
        Boolean found = jdbc.queryForObject("""
                select exists (select 1 from user_reports r
                               left join moderation_reviews v on v.source = 'USER' and v.report_id = r.id
                               where r.reporter_user_id = ? and r.reported_user_id = ? and coalesce(v.status, 'OPEN') in ('OPEN', 'IN_REVIEW'))
                """, Boolean.class, reporterId, reportedId);
        return Boolean.TRUE.equals(found);
    }

    UUID insertUserReport(UUID reportedId, UUID reporterId, UUID organizationId, String reason, String details, Instant at) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into user_reports (id, reported_user_id, reporter_user_id, organization_id, reason, details, created_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """, id, reportedId, reporterId, organizationId, reason, details, odt(at));
        return id;
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime odt(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}

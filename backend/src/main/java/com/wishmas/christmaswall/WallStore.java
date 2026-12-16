package com.wishmas.christmaswall;

import com.wishmas.christmaswall.WallDtos.Filter;
import com.wishmas.christmaswall.WallDtos.PostType;
import com.wishmas.christmaswall.WallDtos.ReportReason;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** SQL for the Christmas Wall. Every query is scoped by event (or by a row already checked to belong to it). */
@Component
class WallStore {

    static final String NAME = "coalesce(nullif(btrim(u.display_name), ''), nullif(btrim(u.full_name), ''), 'A participant')";

    private static final String POST_SELECT = """
            select p.id, p.event_id, p.author_user_id, p.type, p.anonymous, p.title, p.body,
                   %s as author_name,
                   exists (select 1 from user_avatars a where a.user_id = p.author_user_id) as has_avatar,
                   p.image_key, p.image_content_type, p.image_width, p.image_height, p.status,
                   p.pinned_at, p.archived_at, p.edited_at, p.created_at,
                   (select count(*) from wall_likes l where l.post_id = p.id) as like_count,
                   exists (select 1 from wall_likes l where l.post_id = p.id and l.user_id = ?) as liked,
                   (select count(*) from wall_comments c where c.post_id = p.id and c.status = 'VISIBLE') as comment_count
            from wall_posts p join users u on u.id = p.author_user_id
            """.formatted(NAME);

    record PostRow(
            UUID id,
            UUID eventId,
            UUID authorId,
            PostType type,
            boolean anonymous,
            String title,
            String body,
            String authorName,
            boolean hasAvatar,
            String imageKey,
            String imageContentType,
            Integer imageWidth,
            Integer imageHeight,
            boolean hidden,
            Instant pinnedAt,
            Instant archivedAt,
            Instant editedAt,
            Instant createdAt,
            int likeCount,
            boolean liked,
            int commentCount) {}

    record CommentRow(UUID id, UUID postId, UUID eventId, UUID authorId, boolean anonymous, String body, String authorName, boolean hasAvatar,
            boolean hidden, Instant createdAt) {}

    record Cursor(Instant createdAt, UUID id) {}

    record NewPost(UUID id, UUID eventId, UUID authorId, PostType type, boolean anonymous, String title, String body, String imageKey,
            String imageContentType, Integer imageWidth, Integer imageHeight, Integer imageBytes) {}

    record ModerationRow(String kind, UUID id, UUID postId, PostType postType, String title, String body, boolean hasImage, boolean hidden,
            boolean anonymous, String authorName, int openReports, Instant createdAt, Instant lastReportedAt) {}

    private final JdbcTemplate jdbc;

    WallStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ posts

    List<PostRow> feed(UUID eventId, UUID viewerId, Filter filter, Cursor before, int limit) {
        String where = switch (filter) {
            case ALL -> "p.pinned_at is null and p.archived_at is null";
            case ANNOUNCEMENTS -> "p.type = 'ANNOUNCEMENT' and p.archived_at is null";
            case ARCHIVED -> "p.archived_at is not null";
        };
        List<Object> args = new ArrayList<>(List.of(viewerId, eventId));
        String cursor = "";
        if (before != null) {
            cursor = " and (p.created_at, p.id) < (?, ?)";
            args.add(ts(before.createdAt()));
            args.add(before.id());
        }
        args.add(limit);
        return jdbc.query(POST_SELECT + " where p.event_id = ? and p.status = 'VISIBLE' and " + where + cursor
                + " order by p.created_at desc, p.id desc limit ?", WallStore::post, args.toArray());
    }

    List<PostRow> pinned(UUID eventId, UUID viewerId) {
        return jdbc.query(POST_SELECT + """
                 where p.event_id = ? and p.status = 'VISIBLE' and p.pinned_at is not null and p.archived_at is null
                 order by p.pinned_at desc limit 10
                """, WallStore::post, viewerId, eventId);
    }

    Optional<PostRow> latestAnnouncement(UUID eventId, UUID viewerId) {
        return jdbc.query(POST_SELECT + """
                 where p.event_id = ? and p.status = 'VISIBLE' and p.type = 'ANNOUNCEMENT' and p.archived_at is null
                 order by p.created_at desc, p.id desc limit 1
                """, WallStore::post, viewerId, eventId).stream().findFirst();
    }

    Optional<PostRow> post(UUID postId, UUID viewerId) {
        return jdbc.query(POST_SELECT + " where p.id = ?", WallStore::post, viewerId, postId).stream().findFirst();
    }

    void insertPost(NewPost p) {
        jdbc.update("""
                insert into wall_posts (id, event_id, author_user_id, type, anonymous, title, body,
                                        image_key, image_content_type, image_width, image_height, image_bytes)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, p.id(), p.eventId(), p.authorId(), p.type().name(), p.anonymous(), p.title(), p.body(),
                p.imageKey(), p.imageContentType(), p.imageWidth(), p.imageHeight(), p.imageBytes());
    }

    void updatePost(UUID postId, String title, String body) {
        jdbc.update("update wall_posts set title = ?, body = ?, edited_at = clock_timestamp(), updated_at = clock_timestamp() where id = ?",
                title, body, postId);
    }

    /** Deletes the post (comments, likes and reports cascade) and returns its image key, if any. */
    Optional<String> deletePost(UUID postId) {
        return jdbc.query("delete from wall_posts where id = ? returning image_key", (rs, i) -> Optional.ofNullable(rs.getString(1)), postId)
                .stream().findFirst().flatMap(k -> k);
    }

    int pinnedCount(UUID eventId) {
        Integer n = jdbc.queryForObject("select count(*) from wall_posts where event_id = ? and pinned_at is not null and archived_at is null",
                Integer.class, eventId);
        return n == null ? 0 : n;
    }

    void setPinned(UUID postId, boolean pinned) {
        jdbc.update("update wall_posts set pinned_at = " + (pinned ? "clock_timestamp()" : "null") + ", updated_at = clock_timestamp() where id = ?", postId);
    }

    void setArchived(UUID postId, boolean archived) {
        jdbc.update(archived
                ? "update wall_posts set archived_at = clock_timestamp(), pinned_at = null, updated_at = clock_timestamp() where id = ?"
                : "update wall_posts set archived_at = null, updated_at = clock_timestamp() where id = ?", postId);
    }

    void setPostHidden(UUID postId, boolean hidden, UUID moderatorId) {
        jdbc.update("update wall_posts set status = ?, moderated_at = clock_timestamp(), moderated_by = ?, updated_at = clock_timestamp() where id = ?",
                hidden ? "HIDDEN" : "VISIBLE", moderatorId, postId);
    }

    // ------------------------------------------------------------------ likes

    void like(UUID postId, UUID userId) {
        jdbc.update("insert into wall_likes (post_id, user_id) values (?, ?) on conflict do nothing", postId, userId);
    }

    void unlike(UUID postId, UUID userId) {
        jdbc.update("delete from wall_likes where post_id = ? and user_id = ?", postId, userId);
    }

    int likeCount(UUID postId) {
        Integer n = jdbc.queryForObject("select count(*) from wall_likes where post_id = ?", Integer.class, postId);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------------ comments

    private static final String COMMENT_SELECT = """
            select c.id, c.post_id, c.event_id, c.author_user_id, c.anonymous, c.body, %s as author_name,
                   exists (select 1 from user_avatars a where a.user_id = c.author_user_id) as has_avatar, c.status, c.created_at
            from wall_comments c join users u on u.id = c.author_user_id
            """.formatted(NAME);

    List<CommentRow> comments(UUID postId, Cursor after, int limit) {
        if (after == null) {
            return jdbc.query(COMMENT_SELECT + " where c.post_id = ? and c.status = 'VISIBLE' order by c.created_at, c.id limit ?",
                    WallStore::comment, postId, limit);
        }
        return jdbc.query(COMMENT_SELECT + " where c.post_id = ? and c.status = 'VISIBLE' and (c.created_at, c.id) > (?, ?) order by c.created_at, c.id limit ?",
                WallStore::comment, postId, ts(after.createdAt()), after.id(), limit);
    }

    Optional<CommentRow> comment(UUID commentId) {
        return jdbc.query(COMMENT_SELECT + " where c.id = ?", WallStore::comment, commentId).stream().findFirst();
    }

    void insertComment(UUID id, UUID postId, UUID eventId, UUID authorId, boolean anonymous, String body) {
        jdbc.update("insert into wall_comments (id, post_id, event_id, author_user_id, anonymous, body) values (?, ?, ?, ?, ?, ?)",
                id, postId, eventId, authorId, anonymous, body);
    }

    void deleteComment(UUID commentId) {
        jdbc.update("delete from wall_comments where id = ?", commentId);
    }

    void setCommentHidden(UUID commentId, boolean hidden, UUID moderatorId) {
        jdbc.update("update wall_comments set status = ?, moderated_at = clock_timestamp(), moderated_by = ? where id = ?",
                hidden ? "HIDDEN" : "VISIBLE", moderatorId, commentId);
    }

    // ------------------------------------------------------------------ reports

    /** Files a report; false when this person already reported the item. */
    boolean report(UUID id, UUID eventId, UUID postId, UUID commentId, UUID reporterId, ReportReason reason, String details) {
        return jdbc.update("""
                insert into wall_reports (id, event_id, post_id, comment_id, reporter_user_id, reason, details)
                values (?, ?, ?, ?, ?, ?, ?) on conflict do nothing
                """, id, eventId, postId, commentId, reporterId, reason.name(), details) == 1;
    }

    int openReports(String column, UUID targetId) {
        Integer n = jdbc.queryForObject("select count(*) from wall_reports where " + column(column) + " = ? and status = 'OPEN'", Integer.class, targetId);
        return n == null ? 0 : n;
    }

    int openReportsForEvent(UUID eventId) {
        Integer n = jdbc.queryForObject("""
                select count(distinct coalesce(post_id, comment_id)) from wall_reports where event_id = ? and status = 'OPEN'
                """, Integer.class, eventId);
        return n == null ? 0 : n;
    }

    void closeReports(String column, UUID targetId, String status, UUID moderatorId) {
        jdbc.update("update wall_reports set status = ?, resolved_by = ?, resolved_at = now() where " + column(column) + " = ? and status = 'OPEN'",
                status, moderatorId, targetId);
    }

    List<ModerationRow> moderationQueue(UUID eventId) {
        List<ModerationRow> rows = new ArrayList<>(jdbc.query("""
                select 'POST' as kind, p.id, p.id as post_id, p.type, p.title, p.body, p.image_key is not null as has_image,
                       p.status = 'HIDDEN' as hidden, p.anonymous, %s as author_name, p.created_at,
                       count(r.id) filter (where r.status = 'OPEN') as open_reports,
                       max(r.created_at) filter (where r.status = 'OPEN') as last_reported
                from wall_posts p join users u on u.id = p.author_user_id
                left join wall_reports r on r.post_id = p.id
                where p.event_id = ?
                group by p.id, u.id
                having count(r.id) filter (where r.status = 'OPEN') > 0 or p.status = 'HIDDEN'
                order by last_reported desc nulls last, p.created_at desc
                limit 100
                """.formatted(NAME), WallStore::moderation, eventId));
        rows.addAll(jdbc.query("""
                select 'COMMENT' as kind, c.id, c.post_id, null as type, null as title, c.body, false as has_image,
                       c.status = 'HIDDEN' as hidden, c.anonymous, %s as author_name, c.created_at,
                       count(r.id) filter (where r.status = 'OPEN') as open_reports,
                       max(r.created_at) filter (where r.status = 'OPEN') as last_reported
                from wall_comments c join users u on u.id = c.author_user_id
                left join wall_reports r on r.comment_id = c.id
                where c.event_id = ?
                group by c.id, u.id
                having count(r.id) filter (where r.status = 'OPEN') > 0 or c.status = 'HIDDEN'
                order by last_reported desc nulls last, c.created_at desc
                limit 100
                """.formatted(NAME), WallStore::moderation, eventId));
        return rows;
    }

    /** Open report reasons per reported item. */
    Map<UUID, Map<ReportReason, Integer>> openReasons(UUID eventId) {
        return jdbc.query("""
                select coalesce(post_id, comment_id) as target, reason, count(*) as n
                from wall_reports where event_id = ? and status = 'OPEN' group by 1, 2
                """, (rs, i) -> new Object[] {rs.getObject(1, UUID.class), ReportReason.valueOf(rs.getString(2)), rs.getInt(3)}, eventId)
                .stream()
                .collect(Collectors.groupingBy(r -> (UUID) r[0], Collectors.toMap(r -> (ReportReason) r[1], r -> (Integer) r[2])));
    }

    /** The latest few written details of open reports per item (reporters are never included). */
    Map<UUID, List<String>> openDetails(UUID eventId) {
        return jdbc.query("""
                select target, details from (
                    select coalesce(post_id, comment_id) as target, details,
                           row_number() over (partition by coalesce(post_id, comment_id) order by created_at desc) as n
                    from wall_reports where event_id = ? and status = 'OPEN' and details is not null
                ) d where n <= 5
                """, (rs, i) -> Map.entry(rs.getObject(1, UUID.class), rs.getString(2)), eventId)
                .stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    // ------------------------------------------------------------------ helpers

    private static String column(String column) {
        return switch (column) {
            case "post_id", "comment_id" -> column;
            default -> throw new IllegalArgumentException(column);
        };
    }

    static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static PostRow post(ResultSet rs, int i) throws SQLException {
        return new PostRow(
                rs.getObject("id", UUID.class),
                rs.getObject("event_id", UUID.class),
                rs.getObject("author_user_id", UUID.class),
                PostType.valueOf(rs.getString("type")),
                rs.getBoolean("anonymous"),
                rs.getString("title"),
                rs.getString("body"),
                rs.getString("author_name"),
                rs.getBoolean("has_avatar"),
                rs.getString("image_key"),
                rs.getString("image_content_type"),
                integer(rs, "image_width"),
                integer(rs, "image_height"),
                "HIDDEN".equals(rs.getString("status")),
                instant(rs, "pinned_at"),
                instant(rs, "archived_at"),
                instant(rs, "edited_at"),
                instant(rs, "created_at"),
                rs.getInt("like_count"),
                rs.getBoolean("liked"),
                rs.getInt("comment_count"));
    }

    private static CommentRow comment(ResultSet rs, int i) throws SQLException {
        return new CommentRow(
                rs.getObject("id", UUID.class),
                rs.getObject("post_id", UUID.class),
                rs.getObject("event_id", UUID.class),
                rs.getObject("author_user_id", UUID.class),
                rs.getBoolean("anonymous"),
                rs.getString("body"),
                rs.getString("author_name"),
                rs.getBoolean("has_avatar"),
                "HIDDEN".equals(rs.getString("status")),
                instant(rs, "created_at"));
    }

    private static ModerationRow moderation(ResultSet rs, int i) throws SQLException {
        String type = rs.getString("type");
        return new ModerationRow(
                rs.getString("kind"),
                rs.getObject("id", UUID.class),
                rs.getObject("post_id", UUID.class),
                type == null ? null : PostType.valueOf(type),
                rs.getString("title"),
                rs.getString("body"),
                rs.getBoolean("has_image"),
                rs.getBoolean("hidden"),
                rs.getBoolean("anonymous"),
                rs.getString("author_name"),
                rs.getInt("open_reports"),
                instant(rs, "created_at"),
                instant(rs, "last_reported"));
    }
}

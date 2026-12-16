package com.wishmas.moderation;

/**
 * The platform moderation queue is a read-time union of the existing report tables (chat
 * messages, wall posts and comments, users) with the platform review state. Reported content and
 * anonymous authors are NOT part of it: they are fetched separately, with a recorded justification.
 */
public final class ModerationQueries {

    private ModerationQueries() {}

    /** Columns: source, id, reason, details, created_at, reporter_user_id, event_id, organization_id, subject_user_id, local_status. */
    static final String REPORTS = """
            select 'CHAT_MESSAGE' as source, r.id, r.reason, r.details, r.created_at, r.reporter_user_id, r.event_id,
                   e.organization_id, null::uuid as subject_user_id, r.status as local_status
            from chat_message_reports r join events e on e.id = r.event_id
            union all
            select case when r.post_id is not null then 'WALL_POST' else 'WALL_COMMENT' end, r.id, r.reason, r.details, r.created_at,
                   r.reporter_user_id, r.event_id, e.organization_id,
                   case when coalesce(p.anonymous, c.anonymous, false) then null else coalesce(p.author_user_id, c.author_user_id) end,
                   r.status
            from wall_reports r join events e on e.id = r.event_id
            left join wall_posts p on p.id = r.post_id
            left join wall_comments c on c.id = r.comment_id
            union all
            select 'USER', r.id, r.reason, r.details, r.created_at, r.reporter_user_id, null::uuid, r.organization_id, r.reported_user_id, null
            from user_reports r
            """;

    /** Reports whose platform review is still open or in review. */
    public static final String OPEN_COUNT = """
            select count(*) from (%s) q
            left join moderation_reviews v on v.source = q.source and v.report_id = q.id
            where coalesce(v.status, 'OPEN') in ('OPEN', 'IN_REVIEW')
            """.formatted(REPORTS);
}

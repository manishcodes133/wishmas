package com.wishmas.analytics;

import com.wishmas.analytics.AnalyticsDtos.DayPoint;
import com.wishmas.analytics.AnalyticsDtos.EventBreakdown;
import com.wishmas.analytics.AnalyticsDtos.GiftProgress;
import com.wishmas.analytics.AnalyticsDtos.OrganizationAnalytics;
import com.wishmas.analytics.AnalyticsDtos.PlatformAnalytics;
import com.wishmas.analytics.AnalyticsDtos.Rate;
import com.wishmas.memberships.MembershipRole;
import com.wishmas.organizations.OrganizationAccess;
import com.wishmas.security.PlatformAccess;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aggregated statistics for organization owners/admins and for platform staff. Every query is a
 * count; nothing reads wishlist text, message bodies or assignment pairs (gift progress joins
 * assignments only to count gifts per stage).
 */
@Service
public class AnalyticsService {

    static final String ACTIVE_STATUSES = "('REGISTRATION_OPEN', 'REGISTRATION_CLOSED', 'MATCHING', 'ACTIVE', 'REVEAL_PENDING')";

    private final JdbcTemplate jdbc;
    private final OrganizationAccess organizations;
    private final PlatformAccess platform;
    private final Clock clock;

    AnalyticsService(JdbcTemplate jdbc, OrganizationAccess organizations, PlatformAccess platform, Clock clock) {
        this.jdbc = jdbc;
        this.organizations = organizations;
        this.platform = platform;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ organization

    @Transactional(readOnly = true)
    public OrganizationAnalytics organization(UUID organizationId, UUID userId) {
        organizations.withRole(organizationId, userId, MembershipRole.ADMIN);

        Map<String, Long> byStatus = byStatus("select status, count(*) from events where organization_id = ? group by status", organizationId);
        long events = byStatus.values().stream().mapToLong(Long::longValue).sum();

        long participants = count("""
                select count(distinct p.user_id) from event_participants p join events e on e.id = p.event_id
                where e.organization_id = ? and p.status = 'APPROVED'
                """, organizationId);
        long registrations = count("""
                select count(*) from event_participants p join events e on e.id = p.event_id where e.organization_id = ?
                """, organizationId);
        long approved = count("""
                select count(*) from event_participants p join events e on e.id = p.event_id
                where e.organization_id = ? and p.status = 'APPROVED'
                """, organizationId);
        long pending = count("""
                select count(*) from event_participants p join events e on e.id = p.event_id
                where e.organization_id = ? and p.status = 'PENDING_APPROVAL'
                """, organizationId);
        long wishlists = count("""
                select count(*) from event_participants p join events e on e.id = p.event_id
                join event_wishlists w on w.participant_id = p.id and w.completed_at is not null
                where e.organization_id = ? and p.status = 'APPROVED'
                """, organizationId);
        long matchable = count("""
                select count(*) from events where organization_id = ?
                and status in ('REGISTRATION_CLOSED', 'MATCHING', 'ACTIVE', 'REVEAL_PENDING', 'COMPLETED')
                """, organizationId);
        long matched = count("""
                select count(*) from events e where e.organization_id = ?
                and exists (select 1 from matching_runs m where m.event_id = e.id and m.superseded_at is null)
                """, organizationId);
        long running = count("select count(*) from events where organization_id = ? and status not in ('DRAFT', 'CANCELLED')", organizationId);
        GiftProgress gifts = jdbc.queryForObject("""
                select count(*) as total,
                       count(*) filter (where g.id is null or g.status = 'NOT_STARTED') as not_started,
                       count(*) filter (where g.status in ('PLANNING', 'SELECTED')) as planning,
                       count(*) filter (where g.status in ('PURCHASED', 'SHIPPED')) as purchased,
                       count(*) filter (where g.status = 'DELIVERED') as delivered,
                       count(*) filter (where g.status = 'EXCHANGED') as exchanged
                from matching_assignments a
                join matching_runs r on r.id = a.run_id and r.superseded_at is null
                join events e on e.id = r.event_id and e.organization_id = ?
                left join gifts g on g.assignment_id = a.id
                """, (rs, i) -> new GiftProgress(rs.getLong("total"), rs.getLong("not_started"), rs.getLong("planning"),
                        rs.getLong("purchased"), rs.getLong("delivered"), rs.getLong("exchanged")), organizationId);

        List<EventBreakdown> perEvent = jdbc.query("""
                select e.id, e.name, e.status,
                       (select count(*) from event_participants p where p.event_id = e.id and p.status = 'APPROVED') as approved,
                       (select count(*) from event_participants p where p.event_id = e.id and p.status = 'PENDING_APPROVAL') as pending,
                       (select count(*) from event_participants p join event_wishlists w on w.participant_id = p.id and w.completed_at is not null
                        where p.event_id = e.id and p.status = 'APPROVED') as wishlists,
                       r.id is not null as matched,
                       (select count(*) from matching_assignments a where a.run_id = r.id) as assignments,
                       (select count(*) from matching_assignments a join gifts g on g.assignment_id = a.id
                        where a.run_id = r.id and (g.status in ('DELIVERED', 'EXCHANGED') or g.received_confirmed_at is not null)) as delivered
                from events e
                left join matching_runs r on r.event_id = e.id and r.superseded_at is null
                where e.organization_id = ? and e.status <> 'DRAFT'
                order by e.created_at desc
                limit 50
                """, (rs, i) -> new EventBreakdown(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        rs.getString("status"),
                        rs.getLong("approved"),
                        rs.getLong("pending"),
                        rs.getLong("wishlists"),
                        rs.getBoolean("matched"),
                        rs.getLong("assignments"),
                        rs.getLong("delivered")), organizationId);

        return new OrganizationAnalytics(
                organizationId,
                events,
                byStatus,
                participants,
                registrations,
                new Rate(approved, approved + pending),
                new Rate(wishlists, approved),
                new Rate(matched, matchable),
                gifts,
                new Rate(byStatus.getOrDefault("COMPLETED", 0L), running),
                perEvent);
    }

    // ------------------------------------------------------------------ platform

    @Transactional(readOnly = true)
    public PlatformAnalytics platform(UUID userId, int days) {
        platform.requireStaff(userId);
        int window = Math.min(Math.max(days, 7), 90);
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate first = today.minusDays(window - 1L);

        // One range scan per table over the window, grouped by UTC day, then joined onto every day.
        List<DayPoint> trend = jdbc.query("""
                with days as (select g::date as day from generate_series(?::date, ?::date, interval '1 day') g),
                     since as (select (?::date)::timestamp at time zone 'UTC' as t),
                     u as (select (created_at at time zone 'UTC')::date as day, count(*) as n from users
                           where created_at >= (select t from since) group by 1),
                     r as (select (registered_at at time zone 'UTC')::date as day, count(*) as n from event_participants
                           where registered_at >= (select t from since) group by 1),
                     e as (select (created_at at time zone 'UTC')::date as day, count(*) as n from events
                           where created_at >= (select t from since) group by 1),
                     o as (select (created_at at time zone 'UTC')::date as day, count(*) as n from organizations
                           where created_at >= (select t from since) group by 1),
                     m as (select (created_at at time zone 'UTC')::date as day, count(*) as n from chat_messages
                           where created_at >= (select t from since) group by 1),
                     w as (select (created_at at time zone 'UTC')::date as day, count(*) as n from wall_posts
                           where created_at >= (select t from since) group by 1),
                     c as (select (created_at at time zone 'UTC')::date as day, count(*) as n from greeting_cards
                           where created_at >= (select t from since) group by 1)
                select d.day,
                       coalesce(u.n, 0) as users, coalesce(r.n, 0) as registrations, coalesce(e.n, 0) as events,
                       coalesce(o.n, 0) as orgs, coalesce(m.n, 0) as messages, coalesce(w.n, 0) as posts,
                       coalesce(c.n, 0) as cards
                from days d
                left join u on u.day = d.day left join r on r.day = d.day left join e on e.day = d.day
                left join o on o.day = d.day left join m on m.day = d.day left join w on w.day = d.day
                left join c on c.day = d.day
                order by d.day
                """, (rs, i) -> new DayPoint(
                        rs.getObject("day", LocalDate.class),
                        rs.getLong("users"),
                        rs.getLong("registrations"),
                        rs.getLong("events"),
                        rs.getLong("orgs"),
                        rs.getLong("messages"),
                        rs.getLong("posts"),
                        rs.getLong("cards")), first, today, first);

        return new PlatformAnalytics(
                count("select count(*) from organizations"),
                count("select count(*) from users"),
                count("select count(*) from events"),
                count("select count(*) from events where status in " + ACTIVE_STATUSES),
                byStatus("select status, count(*) from events group by status"),
                window,
                trend);
    }

    // ------------------------------------------------------------------ helpers

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private Map<String, Long> byStatus(String sql, Object... args) {
        Map<String, Long> result = new LinkedHashMap<>();
        jdbc.query(sql, rs -> {
            result.put(rs.getString(1), rs.getLong(2));
        }, args);
        return result;
    }
}

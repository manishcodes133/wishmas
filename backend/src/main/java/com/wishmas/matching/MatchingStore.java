package com.wishmas.matching;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SQL for matching. The only queries that read giver/receiver pairs are {@link #recipientOf},
 * {@link #giverOf} and {@link #historicalPairs}; they are package-private and used only by the
 * restricted services in this package.
 */
@Repository
class MatchingStore {

    record Configuration(boolean preventReciprocalPairs, boolean useHistoricalExclusions, Instant updatedAt) {}

    record Exclusion(UUID id, UUID giverUserId, UUID receiverUserId, boolean mutual, String reason, Instant createdAt) {}

    record Run(UUID id, int runNumber, int participantCount, int exclusionCount, UUID executedBy, Instant executedAt, String reason) {}

    record AuditRow(String action, UUID actorUserId, String details, Instant occurredAt, Integer runNumber) {}

    record Eligible(UUID userId, String name) {}

    private final JdbcTemplate jdbc;

    MatchingStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Configuration configuration(UUID eventId) {
        List<Configuration> rows = jdbc.query(
                "select prevent_reciprocal_pairs, use_historical_exclusions, updated_at from matching_configurations where event_id = ?",
                (rs, i) -> new Configuration(rs.getBoolean(1), rs.getBoolean(2), rs.getTimestamp(3).toInstant()),
                eventId);
        return rows.isEmpty() ? new Configuration(true, false, null) : rows.getFirst();
    }

    void saveConfiguration(UUID eventId, boolean preventReciprocal, boolean historical, UUID actor) {
        jdbc.update("""
                insert into matching_configurations (event_id, prevent_reciprocal_pairs, use_historical_exclusions, updated_by_user_id)
                values (?, ?, ?, ?)
                on conflict (event_id) do update set prevent_reciprocal_pairs = excluded.prevent_reciprocal_pairs,
                    use_historical_exclusions = excluded.use_historical_exclusions, updated_by_user_id = excluded.updated_by_user_id
                """, eventId, preventReciprocal, historical, actor);
    }

    List<Exclusion> exclusions(UUID eventId) {
        return jdbc.query(
                "select id, giver_user_id, receiver_user_id, mutual, reason, created_at from matching_exclusions where event_id = ? order by created_at",
                (rs, i) -> new Exclusion(
                        rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), rs.getBoolean(4),
                        rs.getString(5), rs.getTimestamp(6).toInstant()),
                eventId);
    }

    boolean exclusionExists(UUID eventId, UUID giver, UUID receiver) {
        Integer count = jdbc.queryForObject(
                "select count(*) from matching_exclusions where event_id = ? and giver_user_id = ? and receiver_user_id = ?", Integer.class, eventId, giver, receiver);
        return count != null && count > 0;
    }

    UUID addExclusion(UUID eventId, UUID giver, UUID receiver, boolean mutual, String reason, UUID actor) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "insert into matching_exclusions (id, event_id, giver_user_id, receiver_user_id, mutual, reason, created_by_user_id) values (?, ?, ?, ?, ?, ?, ?)",
                id, eventId, giver, receiver, mutual, reason, actor);
        return id;
    }

    boolean deleteExclusion(UUID eventId, UUID exclusionId) {
        return jdbc.update("delete from matching_exclusions where id = ? and event_id = ?", exclusionId, eventId) > 0;
    }

    /** Approved participants who are still active members of the event's organization. */
    List<Eligible> eligible(UUID eventId) {
        return jdbc.query("""
                select p.user_id, coalesce(nullif(btrim(u.display_name), ''), u.full_name)
                from event_participants p
                join events e on e.id = p.event_id
                join memberships m on m.organization_id = e.organization_id and m.user_id = p.user_id and m.status = 'ACTIVE'
                join users u on u.id = p.user_id
                where p.event_id = ? and p.status = 'APPROVED'
                order by p.registered_at
                """, (rs, i) -> new Eligible(rs.getObject(1, UUID.class), rs.getString(2)), eventId);
    }

    int countParticipants(UUID eventId, String status) {
        Integer count = jdbc.queryForObject("select count(*) from event_participants where event_id = ? and status = ?", Integer.class, eventId, status);
        return count == null ? 0 : count;
    }

    int countOnboardingIncomplete(UUID eventId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from event_participants where event_id = ? and status = 'APPROVED' and onboarding_completed_at is null", Integer.class, eventId);
        return count == null ? 0 : count;
    }

    int countWishlistsIncomplete(UUID eventId) {
        Integer count = jdbc.queryForObject("""
                select count(*) from event_participants p
                left join event_wishlists w on w.participant_id = p.id
                where p.event_id = ? and p.status = 'APPROVED' and (w.id is null or w.completed_at is null)
                """, Integer.class, eventId);
        return count == null ? 0 : count;
    }

    /**
     * giver -> receiver pairs from the active matchings of the organization's other (not cancelled)
     * events, encoded as "giver:receiver". Used only to avoid repeating last time's pairs.
     */
    Set<String> historicalPairs(UUID eventId) {
        return new HashSet<>(jdbc.query("""
                select a.giver_user_id::text || ':' || a.receiver_user_id::text
                from matching_assignments a
                join events other on other.id = a.event_id
                join events this_event on this_event.id = ?
                where a.active and other.organization_id = this_event.organization_id and other.id <> this_event.id
                  and other.status <> 'CANCELLED'
                """, (rs, i) -> rs.getString(1), eventId));
    }

    Optional<Run> activeRun(UUID eventId) {
        return jdbc.query("""
                select id, run_number, participant_count, exclusion_count, executed_by_user_id, executed_at, reason
                from matching_runs where event_id = ? and superseded_at is null
                """, (rs, i) -> new Run(
                        rs.getObject(1, UUID.class), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getObject(5, UUID.class),
                        rs.getTimestamp(6).toInstant(), rs.getString(7)), eventId).stream().findFirst();
    }

    int nextRunNumber(UUID eventId) {
        Integer max = jdbc.queryForObject("select coalesce(max(run_number), 0) from matching_runs where event_id = ?", Integer.class, eventId);
        return (max == null ? 0 : max) + 1;
    }

    void supersede(UUID eventId, Instant now) {
        jdbc.update("update matching_assignments set active = false where event_id = ? and active", eventId);
        jdbc.update("update matching_runs set superseded_at = ? where event_id = ? and superseded_at is null", Timestamp.from(now), eventId);
    }

    UUID insertRun(UUID eventId, int runNumber, int participants, int exclusions, UUID actor, Instant now, String reason) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into matching_runs (id, event_id, run_number, participant_count, exclusion_count, executed_by_user_id, executed_at, reason)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, eventId, runNumber, participants, exclusions, actor, Timestamp.from(now), reason);
        return id;
    }

    void insertAssignments(UUID runId, UUID eventId, List<UUID> givers, List<UUID> receivers) {
        jdbc.batchUpdate(
                "insert into matching_assignments (id, run_id, event_id, giver_user_id, receiver_user_id) values (?, ?, ?, ?, ?)",
                new org.springframework.jdbc.core.BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(java.sql.PreparedStatement ps, int i) throws java.sql.SQLException {
                        ps.setObject(1, UUID.randomUUID());
                        ps.setObject(2, runId);
                        ps.setObject(3, eventId);
                        ps.setObject(4, givers.get(i));
                        ps.setObject(5, receivers.get(i));
                    }

                    @Override
                    public int getBatchSize() {
                        return givers.size();
                    }
                });
    }

    /** The caller's current recipient. Restricted: only {@link AssignmentService} may call this. */
    Optional<UUID> recipientOf(UUID eventId, UUID giverUserId) {
        return jdbc.query("select receiver_user_id from matching_assignments where event_id = ? and giver_user_id = ? and active",
                (rs, i) -> rs.getObject(1, UUID.class), eventId, giverUserId).stream().findFirst();
    }

    /** The current giver of a recipient. Restricted: for features that must route to the Santa without revealing them (chat, gifts). */
    Optional<UUID> giverOf(UUID eventId, UUID receiverUserId) {
        return jdbc.query("select giver_user_id from matching_assignments where event_id = ? and receiver_user_id = ? and active",
                (rs, i) -> rs.getObject(1, UUID.class), eventId, receiverUserId).stream().findFirst();
    }

    /** The active assignment by giver or receiver. {@code column} is one of two constants, never user input. */
    Optional<AssignmentService.CurrentAssignment> assignment(UUID eventId, String column, UUID userId) {
        if (!column.equals("giver_user_id") && !column.equals("receiver_user_id")) {
            throw new IllegalArgumentException("column");
        }
        return jdbc.query("select id, run_id, giver_user_id, receiver_user_id from matching_assignments where event_id = ? and active and " + column + " = ?",
                (rs, i) -> new AssignmentService.CurrentAssignment(
                        rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), rs.getObject(4, UUID.class)),
                eventId, userId).stream().findFirst();
    }

    void audit(UUID eventId, UUID runId, String action, UUID actor, String details) {
        jdbc.update("insert into matching_audit (id, event_id, run_id, action, actor_user_id, details) values (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), eventId, runId, action, actor, details);
    }

    List<AuditRow> auditLog(UUID eventId) {
        return jdbc.query("""
                select a.action, a.actor_user_id, a.details, a.occurred_at, r.run_number
                from matching_audit a left join matching_runs r on r.id = a.run_id
                where a.event_id = ? order by a.occurred_at desc limit 50
                """, (rs, i) -> new AuditRow(rs.getString(1), rs.getObject(2, UUID.class), rs.getString(3), rs.getTimestamp(4).toInstant(),
                (Integer) rs.getObject(5)), eventId);
    }
}

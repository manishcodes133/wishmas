package com.wishmas.reveal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SQL for the reveal. The only query that touches assignments reads aggregate counts; no method
 * here returns a giver → receiver pair.
 */
@Repository
class RevealStore {

    static final String NAME = "coalesce(nullif(btrim(u.display_name), ''), nullif(btrim(u.full_name), ''), 'A participant')";

    record SettingsRow(
            boolean guessingEnabled,
            int maxGuesses,
            Instant guessDeadline,
            boolean autoReveal,
            String revealMessage,
            PostRevealChat postRevealChat,
            boolean giftUpdatesAfterReveal,
            Integer archiveAfterDays,
            Instant updatedAt) {

        static final SettingsRow DEFAULTS = new SettingsRow(true, 1, null, true, null, PostRevealChat.READ_ONLY, true, null, null);
    }

    record RevealRow(UUID runId, String trigger, Instant revealedAt, int participantCount, Instant archivedAt) {}

    record GuessRow(UUID guessedUserId, String name, boolean hasAvatar, int attemptNo, Instant createdAt) {}

    record PersonRow(UUID userId, String name, String username, String bio, boolean hasAvatar) {}

    record GiftCounts(int delivered, int exchanged) {}

    private final JdbcTemplate jdbc;

    RevealStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ settings

    SettingsRow settings(UUID eventId) {
        return jdbc.query("""
                select guessing_enabled, max_guesses, guess_deadline, auto_reveal, reveal_message, post_reveal_chat,
                       gift_updates_after_reveal, archive_after_days, updated_at
                from reveal_settings where event_id = ?
                """, (rs, i) -> new SettingsRow(
                        rs.getBoolean("guessing_enabled"),
                        rs.getInt("max_guesses"),
                        instant(rs, "guess_deadline"),
                        rs.getBoolean("auto_reveal"),
                        rs.getString("reveal_message"),
                        PostRevealChat.valueOf(rs.getString("post_reveal_chat")),
                        rs.getBoolean("gift_updates_after_reveal"),
                        (Integer) rs.getObject("archive_after_days"),
                        instant(rs, "updated_at")), eventId)
                .stream().findFirst().orElse(SettingsRow.DEFAULTS);
    }

    void saveSettings(UUID eventId, SettingsRow s, UUID actorId, Instant now) {
        jdbc.update("""
                insert into reveal_settings (event_id, guessing_enabled, max_guesses, guess_deadline, auto_reveal, reveal_message,
                                             post_reveal_chat, gift_updates_after_reveal, archive_after_days, updated_by, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (event_id) do update set
                    guessing_enabled = excluded.guessing_enabled, max_guesses = excluded.max_guesses,
                    guess_deadline = excluded.guess_deadline, auto_reveal = excluded.auto_reveal,
                    reveal_message = excluded.reveal_message, post_reveal_chat = excluded.post_reveal_chat,
                    gift_updates_after_reveal = excluded.gift_updates_after_reveal,
                    archive_after_days = excluded.archive_after_days, updated_by = excluded.updated_by, updated_at = excluded.updated_at
                """, eventId, s.guessingEnabled(), s.maxGuesses(), odt(s.guessDeadline()), s.autoReveal(), s.revealMessage(),
                s.postRevealChat().name(), s.giftUpdatesAfterReveal(), s.archiveAfterDays(), actorId, odt(now));
    }

    // ------------------------------------------------------------------ reveal record

    Optional<RevealRow> reveal(UUID eventId) {
        return jdbc.query("""
                select run_id, trigger, revealed_at, participant_count, archived_at from event_reveals where event_id = ?
                """, (rs, i) -> new RevealRow(
                        rs.getObject("run_id", UUID.class),
                        rs.getString("trigger"),
                        instant(rs, "revealed_at"),
                        rs.getInt("participant_count"),
                        instant(rs, "archived_at")), eventId)
                .stream().findFirst();
    }

    /** The idempotency key: returns false if the event was already revealed. */
    boolean insertReveal(UUID eventId, UUID runId, String trigger, UUID actorId, Instant at, int participantCount) {
        return jdbc.update("""
                insert into event_reveals (event_id, run_id, trigger, revealed_by, revealed_at, participant_count)
                values (?, ?, ?, ?, ?, ?) on conflict (event_id) do nothing
                """, eventId, runId, trigger, actorId, odt(at), participantCount) == 1;
    }

    int assignmentCount(UUID runId) {
        Integer n = jdbc.queryForObject("select count(*) from matching_assignments where run_id = ?", Integer.class, runId);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------------ guessing

    /** Everyone who gives a gift in the run (= every matched participant), minus the caller. */
    List<PersonRow> candidates(UUID runId, UUID exceptUserId) {
        return jdbc.query("""
                select u.id, %s as name,
                       exists (select 1 from user_avatars a where a.user_id = u.id) as has_avatar
                from matching_assignments ma
                join users u on u.id = ma.giver_user_id
                where ma.run_id = ? and ma.giver_user_id <> ?
                order by lower(%s), u.id
                """.formatted(NAME, NAME), (rs, i) -> new PersonRow(
                        rs.getObject("id", UUID.class), rs.getString("name"), null, null, rs.getBoolean("has_avatar")),
                runId, exceptUserId);
    }

    boolean isCandidate(UUID runId, UUID userId) {
        Boolean found = jdbc.queryForObject(
                "select exists (select 1 from matching_assignments where run_id = ? and giver_user_id = ?)", Boolean.class, runId, userId);
        return Boolean.TRUE.equals(found);
    }

    List<GuessRow> guesses(UUID runId, UUID guesserId) {
        return jdbc.query("""
                select g.guessed_user_id, %s as name,
                       exists (select 1 from user_avatars a where a.user_id = g.guessed_user_id) as has_avatar,
                       g.attempt_no, g.created_at
                from santa_guesses g join users u on u.id = g.guessed_user_id
                where g.run_id = ? and g.guesser_user_id = ?
                order by g.attempt_no
                """.formatted(NAME), (rs, i) -> new GuessRow(
                        rs.getObject("guessed_user_id", UUID.class),
                        rs.getString("name"),
                        rs.getBoolean("has_avatar"),
                        rs.getInt("attempt_no"),
                        instant(rs, "created_at")), runId, guesserId);
    }

    void insertGuess(UUID eventId, UUID runId, UUID guesserId, UUID guessedId, int attemptNo, Instant at) {
        jdbc.update("""
                insert into santa_guesses (id, event_id, run_id, guesser_user_id, guessed_user_id, attempt_no, created_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), eventId, runId, guesserId, guessedId, attemptNo, odt(at));
    }

    /** People who made at least one guess in the run. */
    int guessers(UUID runId) {
        Integer n = jdbc.queryForObject("select count(distinct guesser_user_id) from santa_guesses where run_id = ?", Integer.class, runId);
        return n == null ? 0 : n;
    }

    /** After the reveal only: how many guessers named their real Santa (a count, never who). */
    int correctGuessers(UUID runId) {
        Integer n = jdbc.queryForObject("""
                select count(distinct g.guesser_user_id) from santa_guesses g
                join matching_assignments ma on ma.run_id = g.run_id and ma.receiver_user_id = g.guesser_user_id
                where g.run_id = ? and ma.giver_user_id = g.guessed_user_id
                """, Integer.class, runId);
        return n == null ? 0 : n;
    }

    GiftCounts giftCounts(UUID runId) {
        return jdbc.queryForObject("""
                select count(*) filter (where g.status in ('DELIVERED', 'EXCHANGED') or g.received_confirmed_at is not null) as delivered,
                       count(*) filter (where g.status = 'EXCHANGED') as exchanged
                from matching_assignments ma join gifts g on g.assignment_id = ma.id
                where ma.run_id = ?
                """, (rs, i) -> new GiftCounts(rs.getInt("delivered"), rs.getInt("exchanged")), runId);
    }

    Optional<PersonRow> person(UUID userId) {
        return jdbc.query("""
                select u.id, %s as name, p.username, p.bio,
                       exists (select 1 from user_avatars a where a.user_id = u.id) as has_avatar
                from users u left join user_profiles p on p.user_id = u.id
                where u.id = ?
                """.formatted(NAME), (rs, i) -> new PersonRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        rs.getString("username"),
                        rs.getString("bio"),
                        rs.getBoolean("has_avatar")), userId)
                .stream().findFirst();
    }

    // ------------------------------------------------------------------ scheduler

    boolean organizationActive(UUID organizationId) {
        Boolean active = jdbc.queryForObject(
                "select exists (select 1 from organizations where id = ? and status = 'ACTIVE')", Boolean.class, organizationId);
        return Boolean.TRUE.equals(active);
    }

    /** Matched, ACTIVE or REVEAL_PENDING events whose automatic reveal is due, in an active organization. */
    List<UUID> dueReveals(Instant now, int limit) {
        return jdbc.queryForList("""
                select e.id from events e
                join organizations o on o.id = e.organization_id and o.status = 'ACTIVE'
                left join reveal_settings s on s.event_id = e.id
                where e.status in ('ACTIVE', 'REVEAL_PENDING')
                  and e.reveal_scheduled_at <= ?
                  and coalesce(s.auto_reveal, true)
                  and not exists (select 1 from event_reveals r where r.event_id = e.id)
                  and exists (select 1 from matching_runs m where m.event_id = e.id and m.superseded_at is null)
                order by e.reveal_scheduled_at
                limit ?
                """, UUID.class, odt(now), limit);
    }

    /** ACTIVE events whose guessing has closed (its deadline or the reveal time has passed). */
    List<UUID> dueGuessClose(Instant now, int limit) {
        return jdbc.queryForList("""
                select e.id from events e
                join organizations o on o.id = e.organization_id and o.status = 'ACTIVE'
                left join reveal_settings s on s.event_id = e.id
                where e.status = 'ACTIVE'
                  and (s.guess_deadline <= ? or e.reveal_scheduled_at <= ?)
                limit ?
                """, UUID.class, odt(now), odt(now), limit);
    }

    /** Archives revealed events whose configured period has passed. One guarded statement, idempotent. */
    int archiveDue(Instant now) {
        return jdbc.update("""
                update event_reveals r set archived_at = ?
                from reveal_settings s
                where s.event_id = r.event_id and r.archived_at is null and s.archive_after_days is not null
                  and r.revealed_at + make_interval(days => s.archive_after_days) <= ?
                """, odt(now), odt(now));
    }

    // ------------------------------------------------------------------ helpers

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime odt(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}

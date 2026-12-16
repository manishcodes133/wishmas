package com.wishmas.games;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Who may use an event's games and greeting cards, and how each activity is configured.
 *
 * <ul>
 *   <li>Visible to the event's organizers and approved participants (others: 403, or 404 when they
 *       cannot see the event at all).
 *   <li>Playing and sending need an approved participation, the activity enabled by an organizer and
 *       an event that is published and still running (not completed or cancelled).
 *   <li>Every activity is off until enabled (no settings row = off).
 * </ul>
 */
@Component
public class ActivityAccess {

    public enum Activity {
        TRIVIA("Christmas Trivia"),
        EMOJI("Emoji guessing"),
        DAILY_CHALLENGE("Daily challenge"),
        SPIN_WHEEL("Spin wheel"),
        GREETING_CARDS("Greeting cards");

        private final String label;

        Activity(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Settings(Activity activity, boolean enabled, boolean leaderboardEnabled, boolean allowAnonymous, int maxAttempts, int questionCount,
            List<String> questionSets) {

        static Settings defaults(Activity activity) {
            return new Settings(activity, false, true, false, 3, 10, List.of("CLASSIC"));
        }
    }

    /** The caller's standing on one event's activities. */
    public record Context(Event event, UUID userId, boolean organizer, boolean manage, boolean participant, String readOnlyReason, ZoneId zone) {

        public boolean writable() {
            return readOnlyReason == null;
        }

        public UUID eventId() {
            return event.getId();
        }

        public LocalDate today(Clock clock) {
            return LocalDate.now(clock.withZone(zone));
        }
    }

    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final JdbcTemplate jdbc;

    ActivityAccess(EventRepository events, EventAccess access, EventParticipantRepository participants, JdbcTemplate jdbc) {
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.jdbc = jdbc;
    }

    /** Organizers and approved participants. */
    public Context context(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context ctx = access.view(event, userId);
        boolean participant = participants.findByEventIdAndUserId(eventId, userId).map(p -> p.getStatus() == ParticipantStatus.APPROVED).orElse(false);
        if (!ctx.isOrganizer() && !participant) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Games and cards are open to this event's confirmed participants");
        }
        String readOnly = null;
        if (!ctx.organizationActive()) {
            readOnly = "This organization is read-only";
        } else if (event.getStatus() == EventStatus.DRAFT) {
            readOnly = "Publish the event to start its activities";
        } else if (event.getStatus() == EventStatus.CANCELLED) {
            readOnly = "This event was cancelled";
        } else if (event.getStatus() == EventStatus.COMPLETED) {
            readOnly = "This event has ended";
        }
        ZoneId zone;
        try {
            zone = ZoneId.of(event.getTimeZone());
        } catch (RuntimeException ex) {
            zone = ZoneId.of("UTC");
        }
        boolean manage = ctx.isOrganizer() && ctx.organizationActive() && !event.getStatus().isTerminal();
        return new Context(event, userId, ctx.isOrganizer(), manage, participant, readOnly, zone);
    }

    /** A participant using an enabled activity of a running event. */
    public Context player(UUID eventId, UUID userId, Activity activity) {
        Context ctx = context(eventId, userId);
        requireEnabled(ctx, activity);
        if (!ctx.participant()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only confirmed participants can take part");
        }
        if (!ctx.writable()) {
            throw new BusinessRuleException(ctx.readOnlyReason());
        }
        return ctx;
    }

    /** Read access to an enabled activity (organizers and participants). */
    public Context viewer(UUID eventId, UUID userId, Activity activity) {
        Context ctx = context(eventId, userId);
        requireEnabled(ctx, activity);
        return ctx;
    }

    private void requireEnabled(Context ctx, Activity activity) {
        if (!settings(ctx.eventId(), activity).enabled()) {
            throw new BusinessRuleException(activity.label() + " isn't turned on for this event");
        }
    }

    public Settings settings(UUID eventId, Activity activity) {
        return all(eventId).get(activity);
    }

    public Map<Activity, Settings> all(UUID eventId) {
        Map<Activity, Settings> map = new EnumMap<>(Activity.class);
        for (Activity a : Activity.values()) {
            map.put(a, Settings.defaults(a));
        }
        jdbc.query("""
                select activity, enabled, leaderboard_enabled, allow_anonymous, max_attempts, question_count, question_sets
                from event_activities where event_id = ?
                """, rs -> {
            Activity a = Activity.valueOf(rs.getString(1));
            map.put(a, new Settings(a, rs.getBoolean(2), rs.getBoolean(3), rs.getBoolean(4), rs.getInt(5), rs.getInt(6),
                    Arrays.asList(rs.getString(7).split(","))));
        }, eventId);
        return map;
    }

    void save(UUID eventId, Settings s, UUID actorId) {
        jdbc.update("""
                insert into event_activities (event_id, activity, enabled, leaderboard_enabled, allow_anonymous, max_attempts, question_count, question_sets, updated_by)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (event_id, activity) do update set enabled = excluded.enabled, leaderboard_enabled = excluded.leaderboard_enabled,
                    allow_anonymous = excluded.allow_anonymous, max_attempts = excluded.max_attempts, question_count = excluded.question_count,
                    question_sets = excluded.question_sets, updated_by = excluded.updated_by, updated_at = now()
                """, eventId, s.activity().name(), s.enabled(), s.leaderboardEnabled(), s.allowAnonymous(), s.maxAttempts(), s.questionCount(),
                String.join(",", s.questionSets()), actorId);
    }

    /** SQL for a user's display name, given the users table aliased {@code u}. */
    public static final String NAME = "coalesce(nullif(btrim(u.display_name), ''), nullif(btrim(u.full_name), ''), 'A participant')";
}

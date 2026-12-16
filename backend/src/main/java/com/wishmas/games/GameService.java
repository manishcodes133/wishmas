package com.wishmas.games;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.ActivityAccess.Context;
import com.wishmas.games.ActivityAccess.Settings;
import com.wishmas.games.GameDtos.ActivitySettings;
import com.wishmas.games.GameDtos.ActivityView;
import com.wishmas.games.GameDtos.CreateQuestion;
import com.wishmas.games.GameDtos.CustomQuestion;
import com.wishmas.games.GameDtos.Leaderboard;
import com.wishmas.games.GameDtos.LeaderboardEntry;
import com.wishmas.games.GameDtos.MyProgress;
import com.wishmas.games.GameDtos.Overview;
import com.wishmas.games.GameDtos.TriviaSetView;
import com.wishmas.games.GameDtos.UpdateSettings;
import java.sql.Array;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Activity settings (organizers), the games dashboard, organizer trivia questions and leaderboards. */
@Service
public class GameService {

    static final int MAX_CUSTOM_QUESTIONS = 100;

    private final ActivityAccess access;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    GameService(ActivityAccess access, JdbcTemplate jdbc, Clock clock) {
        this.access = access;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ overview & settings

    @Transactional(readOnly = true)
    public Overview overview(UUID eventId, UUID userId) {
        Context ctx = access.context(eventId, userId);
        Map<Activity, Settings> all = access.all(eventId);
        List<ActivityView> views = new ArrayList<>();
        for (Activity a : Activity.values()) {
            Settings s = all.get(a);
            // Participants only see what is switched on; organizers see everything to configure it.
            if (!s.enabled() && !ctx.organizer()) {
                continue;
            }
            views.add(new ActivityView(view(s), ctx.participant() && s.enabled() ? progress(ctx, a, s) : null));
        }
        int custom = customCount(eventId);
        List<TriviaSetView> sets = GameCatalog.TRIVIA_SETS.stream()
                .map(set -> new TriviaSetView(set.key(), set.label(), set.description(),
                        GameCatalog.CUSTOM_SET.equals(set.key()) ? custom : (int) GameCatalog.TRIVIA.stream().filter(q -> q.set().equals(set.key())).count()))
                .toList();
        return new Overview(ctx.manage(), ctx.participant(), ctx.readOnlyReason(), views, sets);
    }

    @Transactional
    public ActivitySettings update(UUID eventId, Activity activity, UUID userId, UpdateSettings request) {
        Context ctx = manager(eventId, userId);
        Settings current = access.settings(eventId, activity);
        List<String> sets = current.questionSets();
        if (request.questionSets() != null) {
            sets = List.copyOf(new LinkedHashSet<>(request.questionSets()));
            if (sets.isEmpty()) {
                throw new FieldValidationException("questionSets", "Choose at least one question set");
            }
            for (String set : sets) {
                if (!GameCatalog.isTriviaSet(set)) {
                    throw new FieldValidationException("questionSets", "Unknown question set: " + set);
                }
            }
        }
        Settings next = new Settings(
                activity,
                request.enabled(),
                request.leaderboardEnabled() == null ? current.leaderboardEnabled() : request.leaderboardEnabled(),
                request.allowAnonymous() == null ? current.allowAnonymous() : request.allowAnonymous(),
                request.maxAttempts() == null ? current.maxAttempts() : request.maxAttempts(),
                request.questionCount() == null ? current.questionCount() : request.questionCount(),
                sets);
        access.save(ctx.eventId(), next, userId);
        return view(next);
    }

    private static ActivitySettings view(Settings s) {
        return new ActivitySettings(s.activity(), s.activity().label(), s.enabled(), s.leaderboardEnabled(), s.allowAnonymous(), s.maxAttempts(),
                s.questionCount(), s.questionSets());
    }

    private Context manager(UUID eventId, UUID userId) {
        Context ctx = access.context(eventId, userId);
        if (!ctx.organizer()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can configure games and cards");
        }
        if (!ctx.manage()) {
            throw new BusinessRuleException(ctx.readOnlyReason() != null ? ctx.readOnlyReason() : "This event can no longer be changed");
        }
        return ctx;
    }

    private MyProgress progress(Context ctx, Activity activity, Settings settings) {
        UUID e = ctx.eventId();
        UUID u = ctx.userId();
        return switch (activity) {
            case TRIVIA -> jdbc.queryForObject("""
                    select count(*), max(score) filter (where status = 'COMPLETED'), bool_or(status = 'IN_PROGRESS')
                    from trivia_sessions where event_id = ? and user_id = ?
                    """, (rs, i) -> new MyProgress(rs.getInt(1), (Integer) rs.getObject(2), rs.getBoolean(3), null, null, null, null, null, null, null, null), e, u);
            case EMOJI -> jdbc.queryForObject("""
                    select count(*) filter (where solved_at is not null), coalesce(sum(points), 0) from emoji_progress where event_id = ? and user_id = ?
                    """, (rs, i) -> new MyProgress(null, null, null, rs.getInt(1), GameCatalog.EMOJI.size(), rs.getInt(2), null, null, null, null, null), e, u);
            case DAILY_CHALLENGE -> {
                List<LocalDate> days = completionDates(e, u);
                LocalDate today = ctx.today(clock);
                yield new MyProgress(null, null, null, null, null, null, days.contains(today), days.size(), streak(days, today), null, null);
            }
            case SPIN_WHEEL -> new MyProgress(null, null, null, null, null, null, null, null, null,
                    exists("select 1 from spin_results where event_id = ? and user_id = ? and spin_date = ?", e, u, ctx.today(clock)), null);
            case GREETING_CARDS -> new MyProgress(null, null, null, null, null, null, null, null, null, null, count("""
                    select count(*) from greeting_cards
                    where event_id = ? and recipient_user_id = ? and status = 'DELIVERED' and read_at is null and not recipient_removed
                    """, e, u));
        };
    }

    List<LocalDate> completionDates(UUID eventId, UUID userId) {
        return jdbc.query("select challenge_date from daily_challenge_completions where event_id = ? and user_id = ? order by challenge_date desc",
                (rs, i) -> rs.getObject(1, LocalDate.class), eventId, userId);
    }

    /** Consecutive days up to today (or yesterday, while today is still open). */
    static int streak(List<LocalDate> daysDesc, LocalDate today) {
        LocalDate expected = daysDesc.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        for (LocalDate day : daysDesc) {
            if (day.isAfter(expected)) {
                continue;
            }
            if (!day.equals(expected)) {
                break;
            }
            streak++;
            expected = expected.minusDays(1);
        }
        return streak;
    }

    private boolean exists(String sql, Object... args) {
        return !jdbc.queryForList(sql, args).isEmpty();
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------------ custom trivia questions

    @Transactional(readOnly = true)
    public List<CustomQuestion> customQuestions(UUID eventId, UUID userId) {
        Context ctx = access.context(eventId, userId);
        if (!ctx.organizer()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can see the answers to custom questions");
        }
        return jdbc.query("select id, question, options, correct_index, created_at from trivia_questions where event_id = ? order by created_at",
                (rs, i) -> new CustomQuestion(rs.getObject(1, UUID.class), rs.getString(2), strings(rs.getArray(3)), rs.getInt(4),
                        rs.getObject(5, OffsetDateTime.class).toInstant()), eventId);
    }

    @Transactional
    public CustomQuestion addQuestion(UUID eventId, UUID userId, CreateQuestion request) {
        manager(eventId, userId);
        List<String> options = request.options().stream().map(String::strip).toList();
        if (new LinkedHashSet<>(options.stream().map(String::toLowerCase).toList()).size() != options.size()) {
            throw new FieldValidationException("options", "Each answer must be different");
        }
        if (request.correctIndex() >= options.size()) {
            throw new FieldValidationException("correctIndex", "Choose which answer is correct");
        }
        if (customCount(eventId) >= MAX_CUSTOM_QUESTIONS) {
            throw new BusinessRuleException("An event can have at most " + MAX_CUSTOM_QUESTIONS + " custom questions");
        }
        UUID id = UUID.randomUUID();
        jdbc.update(con -> {
            var ps = con.prepareStatement("insert into trivia_questions (id, event_id, question, options, correct_index, created_by) values (?, ?, ?, ?, ?, ?)");
            ps.setObject(1, id);
            ps.setObject(2, eventId);
            ps.setString(3, request.question().strip());
            ps.setArray(4, con.createArrayOf("text", options.toArray()));
            ps.setInt(5, request.correctIndex());
            ps.setObject(6, userId);
            return ps;
        });
        return customQuestions(eventId, userId).stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public void deleteQuestion(UUID eventId, UUID questionId, UUID userId) {
        manager(eventId, userId);
        if (jdbc.update("delete from trivia_questions where id = ? and event_id = ?", questionId, eventId) == 0) {
            throw new ResourceNotFoundException("Question");
        }
    }

    int customCount(UUID eventId) {
        return count("select count(*) from trivia_questions where event_id = ?", eventId);
    }

    static List<String> strings(Array array) throws SQLException {
        return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
    }

    // ------------------------------------------------------------------ leaderboards

    @Transactional(readOnly = true)
    public Leaderboard leaderboard(UUID eventId, Activity activity, UUID userId) {
        Context ctx = access.viewer(eventId, userId, activity);
        Settings s = access.settings(eventId, activity);
        String scoreSql = switch (activity) {
            case TRIVIA -> "select user_id, max(score) as score, min(completed_at) as at from trivia_sessions where event_id = ? and status = 'COMPLETED' group by user_id";
            case EMOJI -> "select user_id, sum(points) as score, max(updated_at) as at from emoji_progress where event_id = ? group by user_id having sum(points) > 0";
            case DAILY_CHALLENGE -> "select user_id, count(*) as score, max(completed_at) as at from daily_challenge_completions where event_id = ? group by user_id";
            default -> throw new BusinessRuleException(activity.label() + " has no leaderboard");
        };
        String label = switch (activity) {
            case TRIVIA -> "Best score";
            case EMOJI -> "Points";
            default -> "Days completed";
        };
        if (!s.leaderboardEnabled()) {
            return new Leaderboard(activity, false, label, List.of(), null);
        }
        // Approved participants only; ties go to whoever got there first.
        List<LeaderboardEntry> all = jdbc.query("""
                select s.user_id, %s as name, exists (select 1 from user_avatars a where a.user_id = s.user_id) as has_avatar, s.score
                from (%s) s
                join users u on u.id = s.user_id
                join event_participants p on p.event_id = ? and p.user_id = s.user_id and p.status = 'APPROVED'
                order by s.score desc, s.at asc
                """.formatted(ActivityAccess.NAME, scoreSql), (rs, i) -> new LeaderboardEntry(i + 1, rs.getObject(1, UUID.class), rs.getString(2),
                rs.getBoolean(3), rs.getInt(4), rs.getObject(1, UUID.class).equals(userId)), eventId, eventId);
        LeaderboardEntry mine = all.stream().filter(LeaderboardEntry::me).findFirst().orElse(null);
        return new Leaderboard(activity, true, label, all.stream().limit(20).toList(), ctx.participant() ? mine : null);
    }
}

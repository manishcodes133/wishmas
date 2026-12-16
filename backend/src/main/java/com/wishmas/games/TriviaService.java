package com.wishmas.games;

import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.ActivityAccess.Context;
import com.wishmas.games.ActivityAccess.Settings;
import com.wishmas.games.GameDtos.AnswerRequest;
import com.wishmas.games.GameDtos.AnswerResult;
import com.wishmas.games.GameDtos.Question;
import com.wishmas.games.GameDtos.TriviaSession;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Christmas Trivia. The server picks and orders the questions when an attempt starts, sends one
 * question at a time without its answer, checks each answer and keeps the score: the client never
 * reports a score. Each correct answer is worth {@value #POINTS_PER_CORRECT} points; the best
 * completed attempt counts for the leaderboard.
 */
@Service
public class TriviaService {

    static final int POINTS_PER_CORRECT = 10;
    private static final String CUSTOM_PREFIX = "custom:";
    private static final String REMOVED = "This question was removed by the organizers.";

    private final ActivityAccess access;
    private final JdbcTemplate jdbc;
    private final RateLimiter limiter;
    private final SecureRandom random = new SecureRandom();

    TriviaService(ActivityAccess access, JdbcTemplate jdbc, RateLimiter limiter) {
        this.access = access;
        this.jdbc = jdbc;
        this.limiter = limiter;
    }

    private record SessionRow(UUID id, int attemptNo, List<String> keys, boolean finished, int score, int correctCount) {}

    private record Loaded(String question, List<String> options, int correctIndex) {}

    @Transactional(readOnly = true)
    public Optional<TriviaSession> current(UUID eventId, UUID userId) {
        Context ctx = access.player(eventId, userId, Activity.TRIVIA);
        Settings s = access.settings(eventId, Activity.TRIVIA);
        return running(ctx, false).map(r -> view(ctx, r, s));
    }

    @Transactional
    public TriviaSession start(UUID eventId, UUID userId) {
        Context ctx = access.player(eventId, userId, Activity.TRIVIA);
        Settings s = access.settings(eventId, Activity.TRIVIA);
        Optional<SessionRow> running = running(ctx, true);
        if (running.isPresent()) {
            return view(ctx, running.get(), s);
        }
        Integer used = jdbc.queryForObject("select count(*) from trivia_sessions where event_id = ? and user_id = ?", Integer.class, eventId, userId);
        int attempts = used == null ? 0 : used;
        if (attempts >= s.maxAttempts()) {
            throw new BusinessRuleException("You’ve used all " + s.maxAttempts() + " attempts");
        }
        List<String> pool = new ArrayList<>();
        for (String set : s.questionSets()) {
            if (GameCatalog.CUSTOM_SET.equals(set)) {
                pool.addAll(jdbc.query("select id from trivia_questions where event_id = ?", (rs, i) -> CUSTOM_PREFIX + rs.getObject(1, UUID.class), eventId));
            } else {
                GameCatalog.TRIVIA.stream().filter(q -> q.set().equals(set)).forEach(q -> pool.add(q.key()));
            }
        }
        if (pool.size() < 3) {
            throw new BusinessRuleException("This quiz doesn’t have enough questions yet");
        }
        Collections.shuffle(pool, random);
        List<String> keys = List.copyOf(pool.subList(0, Math.min(s.questionCount(), pool.size())));
        UUID id = UUID.randomUUID();
        try {
            jdbc.update(con -> {
                var ps = con.prepareStatement("insert into trivia_sessions (id, event_id, user_id, attempt_no, question_keys) values (?, ?, ?, ?, ?)");
                ps.setObject(1, id);
                ps.setObject(2, eventId);
                ps.setObject(3, userId);
                ps.setInt(4, attempts + 1);
                ps.setArray(5, con.createArrayOf("text", keys.toArray()));
                return ps;
            });
        } catch (DuplicateKeyException ex) {
            throw new ConflictException("An attempt was just started; reload to continue it");
        }
        return view(ctx, new SessionRow(id, attempts + 1, keys, false, 0, 0), s);
    }

    @Transactional
    public AnswerResult answer(UUID eventId, UUID sessionId, UUID userId, AnswerRequest request) {
        Context ctx = access.player(eventId, userId, Activity.TRIVIA);
        Settings s = access.settings(eventId, Activity.TRIVIA);
        limiter.hit("games:trivia", userId.toString(), 60, Duration.ofMinutes(1));
        SessionRow session = jdbc.query("""
                select id, attempt_no, question_keys, status = 'COMPLETED', score, correct_count
                from trivia_sessions where id = ? and event_id = ? and user_id = ? for update
                """, (rs, i) -> row(rs), sessionId, eventId, userId).stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("Attempt"));
        if (session.finished()) {
            throw new ConflictException("This attempt is already finished");
        }
        int position = answered(sessionId);
        if (request.position() != position) {
            throw new ConflictException("That question was already answered; reload to continue");
        }
        Loaded question = load(eventId, session.keys().get(position));
        if (request.choice() >= question.options().size()) {
            throw new FieldValidationException("choice", "Choose one of the answers");
        }
        boolean correct = question.correctIndex() >= 0 && request.choice() == question.correctIndex();
        int points = correct ? POINTS_PER_CORRECT : 0;
        jdbc.update("insert into trivia_answers (session_id, position, question_key, chosen_index, correct, points) values (?, ?, ?, ?, ?, ?)",
                sessionId, position, session.keys().get(position), request.choice(), correct, points);
        boolean finished = position + 1 >= session.keys().size();
        jdbc.update("""
                update trivia_sessions set score = score + ?, correct_count = correct_count + ?,
                    status = case when ? then 'COMPLETED' else status end, completed_at = case when ? then now() else completed_at end
                where id = ?
                """, points, correct ? 1 : 0, finished, finished, sessionId);
        SessionRow updated = new SessionRow(session.id(), session.attemptNo(), session.keys(), finished, session.score() + points,
                session.correctCount() + (correct ? 1 : 0));
        return new AnswerResult(correct, question.correctIndex(), points, view(ctx, updated, s));
    }

    private Optional<SessionRow> running(Context ctx, boolean lock) {
        return jdbc.query("""
                select id, attempt_no, question_keys, status = 'COMPLETED', score, correct_count
                from trivia_sessions where event_id = ? and user_id = ? and status = 'IN_PROGRESS'
                """ + (lock ? " for update" : ""), (rs, i) -> row(rs), ctx.eventId(), ctx.userId()).stream().findFirst();
    }

    private static SessionRow row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new SessionRow(rs.getObject(1, UUID.class), rs.getInt(2), GameService.strings(rs.getArray(3)), rs.getBoolean(4), rs.getInt(5), rs.getInt(6));
    }

    private int answered(UUID sessionId) {
        Integer n = jdbc.queryForObject("select count(*) from trivia_answers where session_id = ?", Integer.class, sessionId);
        return n == null ? 0 : n;
    }

    private TriviaSession view(Context ctx, SessionRow r, Settings s) {
        int answered = r.finished() ? r.keys().size() : answered(r.id());
        Question current = null;
        if (!r.finished() && answered < r.keys().size()) {
            Loaded q = load(ctx.eventId(), r.keys().get(answered));
            current = new Question(answered, q.question(), q.options());
        }
        return new TriviaSession(r.id(), r.attemptNo(), s.maxAttempts(), r.keys().size(), answered, r.score(), r.correctCount(), r.finished(), current);
    }

    /** A question by key. A custom question deleted mid-attempt becomes a 0-point "continue" step. */
    private Loaded load(UUID eventId, String key) {
        if (key.startsWith(CUSTOM_PREFIX)) {
            UUID id;
            try {
                id = UUID.fromString(key.substring(CUSTOM_PREFIX.length()));
            } catch (IllegalArgumentException ex) {
                return new Loaded(REMOVED, List.of("Continue"), -1);
            }
            return jdbc.query("select question, options, correct_index from trivia_questions where id = ? and event_id = ?",
                    (rs, i) -> new Loaded(rs.getString(1), GameService.strings(rs.getArray(2)), rs.getInt(3)), id, eventId)
                    .stream().findFirst().orElse(new Loaded(REMOVED, List.of("Continue"), -1));
        }
        return GameCatalog.trivia(key)
                .map(q -> new Loaded(q.question(), q.options(), q.correctIndex()))
                .orElse(new Loaded(REMOVED, List.of("Continue"), -1));
    }
}

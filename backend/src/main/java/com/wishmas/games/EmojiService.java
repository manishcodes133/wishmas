package com.wishmas.games;

import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.ActivityAccess.Context;
import com.wishmas.games.GameCatalog.EmojiPuzzle;
import com.wishmas.games.GameDtos.EmojiBoard;
import com.wishmas.games.GameDtos.GuessResult;
import com.wishmas.games.GameDtos.Puzzle;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Emoji guessing. Answers stay on the server until a puzzle is solved or its guesses are used up.
 * A solve earns 3, 2 or 1 points for the first, second or third guess; giving up earns nothing.
 */
@Service
public class EmojiService {

    static final int MAX_GUESSES = 3;

    private final ActivityAccess access;
    private final JdbcTemplate jdbc;
    private final RateLimiter limiter;

    EmojiService(ActivityAccess access, JdbcTemplate jdbc, RateLimiter limiter) {
        this.access = access;
        this.jdbc = jdbc;
        this.limiter = limiter;
    }

    private record Progress(int attempts, boolean solved, boolean gaveUp, int points) {

        boolean finished() {
            return solved || gaveUp || attempts >= MAX_GUESSES;
        }
    }

    private static final Progress NONE = new Progress(0, false, false, 0);

    @Transactional(readOnly = true)
    public EmojiBoard board(UUID eventId, UUID userId) {
        access.player(eventId, userId, Activity.EMOJI);
        Map<String, Progress> progress = new HashMap<>();
        jdbc.query("select puzzle_key, attempts, solved_at is not null, gave_up, points from emoji_progress where event_id = ? and user_id = ?",
                rs -> {
                    progress.put(rs.getString(1), new Progress(rs.getInt(2), rs.getBoolean(3), rs.getBoolean(4), rs.getInt(5)));
                }, eventId, userId);
        List<Puzzle> puzzles = GameCatalog.EMOJI.stream().map(p -> view(p, progress.getOrDefault(p.key(), NONE))).toList();
        return new EmojiBoard(puzzles, puzzles.stream().mapToInt(Puzzle::points).sum(), (int) puzzles.stream().filter(Puzzle::solved).count());
    }

    @Transactional
    public GuessResult guess(UUID eventId, String key, UUID userId, String guess) {
        Context ctx = access.player(eventId, userId, Activity.EMOJI);
        EmojiPuzzle puzzle = GameCatalog.emoji(key).orElseThrow(() -> new ResourceNotFoundException("Puzzle"));
        limiter.hit("games:emoji", userId.toString(), 30, Duration.ofMinutes(1));
        Progress p = lock(ctx, key);
        if (p.finished()) {
            throw new ConflictException("This puzzle is already finished");
        }
        int attempts = p.attempts() + 1;
        boolean correct = GameCatalog.matches(puzzle, guess);
        int points = correct ? MAX_GUESSES + 1 - attempts : 0;
        jdbc.update("""
                update emoji_progress set attempts = ?, solved_at = case when ? then now() else solved_at end, points = ?, updated_at = now()
                where event_id = ? and user_id = ? and puzzle_key = ?
                """, attempts, correct, points, ctx.eventId(), userId, key);
        return new GuessResult(correct, view(puzzle, new Progress(attempts, correct, false, points)));
    }

    @Transactional
    public Puzzle giveUp(UUID eventId, String key, UUID userId) {
        Context ctx = access.player(eventId, userId, Activity.EMOJI);
        EmojiPuzzle puzzle = GameCatalog.emoji(key).orElseThrow(() -> new ResourceNotFoundException("Puzzle"));
        Progress p = lock(ctx, key);
        if (p.solved()) {
            throw new ConflictException("You already solved this puzzle");
        }
        jdbc.update("update emoji_progress set gave_up = true, updated_at = now() where event_id = ? and user_id = ? and puzzle_key = ?",
                ctx.eventId(), userId, key);
        return view(puzzle, new Progress(p.attempts(), false, true, 0));
    }

    /** The caller's row for this puzzle, created if needed and locked for this transaction. */
    private Progress lock(Context ctx, String key) {
        jdbc.update("insert into emoji_progress (event_id, user_id, puzzle_key) values (?, ?, ?) on conflict do nothing", ctx.eventId(), ctx.userId(), key);
        return jdbc.queryForObject("""
                select attempts, solved_at is not null, gave_up, points from emoji_progress
                where event_id = ? and user_id = ? and puzzle_key = ? for update
                """, (rs, i) -> new Progress(rs.getInt(1), rs.getBoolean(2), rs.getBoolean(3), rs.getInt(4)), ctx.eventId(), ctx.userId(), key);
    }

    private static Puzzle view(EmojiPuzzle p, Progress progress) {
        boolean finished = progress.finished();
        return new Puzzle(p.key(), p.emoji(), p.hint(), progress.attempts(), MAX_GUESSES, progress.solved(), finished, progress.points(),
                finished ? p.answer() : null);
    }
}

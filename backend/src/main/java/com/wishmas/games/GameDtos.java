package com.wishmas.games;

import com.wishmas.games.ActivityAccess.Activity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Games API shapes. Correct answers are never sent before the question has been answered. */
public final class GameDtos {

    private GameDtos() {}

    static final String TEXT = "^[^\\p{Cc}<>]*$";
    static final String MULTILINE = "^(?:[^\\p{Cc}]|[\\n\\r\\t])*$";

    // ------------------------------------------------------------------ settings & overview

    public record ActivitySettings(
            Activity activity,
            String label,
            boolean enabled,
            boolean leaderboardEnabled,
            boolean allowAnonymous,
            int maxAttempts,
            int questionCount,
            List<String> questionSets) {}

    public record UpdateSettings(
            @NotNull Boolean enabled,
            Boolean leaderboardEnabled,
            Boolean allowAnonymous,
            @Min(1) @Max(20) Integer maxAttempts,
            @Min(3) @Max(30) Integer questionCount,
            List<@Pattern(regexp = "^[A-Z_]{2,40}$") String> questionSets) {}

    @Schema(description = "The caller's own progress; fields that don't apply are null")
    public record MyProgress(
            Integer attemptsUsed,
            Integer bestScore,
            Boolean inProgress,
            Integer solved,
            Integer total,
            Integer points,
            Boolean doneToday,
            Integer completions,
            Integer streak,
            Boolean spunToday,
            Integer unreadCards) {}

    public record ActivityView(ActivitySettings settings, MyProgress progress) {}

    public record TriviaSetView(String key, String label, String description, int questions) {}

    public record Overview(
            boolean canConfigure,
            boolean participant,
            @Schema(description = "Why nobody can play right now, or null") String readOnlyReason,
            List<ActivityView> activities,
            List<TriviaSetView> triviaSets) {}

    // ------------------------------------------------------------------ custom trivia

    public record CustomQuestion(UUID id, String question, List<String> options, int correctIndex, Instant createdAt) {}

    public record CreateQuestion(
            @NotBlank @Size(min = 5, max = 300) @Pattern(regexp = TEXT, message = "contains invalid characters") String question,
            @NotEmpty @Size(min = 2, max = 4) List<@NotBlank @Size(max = 120) @Pattern(regexp = TEXT, message = "contains invalid characters") String> options,
            @NotNull @Min(0) @Max(3) Integer correctIndex) {}

    // ------------------------------------------------------------------ trivia

    public record Question(int position, String question, List<String> options) {}

    public record TriviaSession(
            UUID id,
            int attemptNo,
            int maxAttempts,
            int total,
            int answered,
            int score,
            int correctCount,
            boolean finished,
            @Schema(description = "The next question, or null when finished") Question current) {}

    public record AnswerRequest(@NotNull @Min(0) Integer position, @NotNull @Min(0) @Max(3) Integer choice) {}

    public record AnswerResult(boolean correct, int correctIndex, int points, TriviaSession session) {}

    // ------------------------------------------------------------------ emoji

    public record Puzzle(String key, String emoji, String hint, int attempts, int maxGuesses, boolean solved, boolean finished, int points,
            @Schema(description = "Only once solved or finished") String answer) {}

    public record EmojiBoard(List<Puzzle> puzzles, int points, int solved) {}

    public record GuessRequest(@NotBlank @Size(max = 100) @Pattern(regexp = TEXT, message = "contains invalid characters") String guess) {}

    public record GuessResult(boolean correct, Puzzle puzzle) {}

    // ------------------------------------------------------------------ daily challenge

    public record ChallengeView(String key, String title, String description) {}

    public record DayEntry(LocalDate date, String title, boolean completed) {}

    public record DailyView(
            LocalDate date,
            ChallengeView challenge,
            boolean completedToday,
            String myResponse,
            int completions,
            int streak,
            List<DayEntry> recent,
            @Schema(description = "Organizers: participants who completed today's challenge") Integer completedTodayCount) {}

    public record CompleteRequest(@Size(max = 500) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String response) {}

    // ------------------------------------------------------------------ spin wheel

    public record Outcome(String key, String label, String description) {}

    public record SpinResult(int index, Outcome outcome, Instant spunAt, boolean completed) {}

    public record SpinView(List<Outcome> outcomes, SpinResult today, boolean canSpin) {}

    // ------------------------------------------------------------------ leaderboards

    public record LeaderboardEntry(int rank, UUID userId, String displayName, boolean hasAvatar, int score, boolean me) {}

    public record Leaderboard(Activity activity, boolean enabled, String scoreLabel, List<LeaderboardEntry> entries, LeaderboardEntry mine) {}
}

package com.wishmas.games;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.GameDtos.ActivitySettings;
import com.wishmas.games.GameDtos.AnswerRequest;
import com.wishmas.games.GameDtos.AnswerResult;
import com.wishmas.games.GameDtos.CompleteRequest;
import com.wishmas.games.GameDtos.CreateQuestion;
import com.wishmas.games.GameDtos.CustomQuestion;
import com.wishmas.games.GameDtos.DailyView;
import com.wishmas.games.GameDtos.EmojiBoard;
import com.wishmas.games.GameDtos.GuessRequest;
import com.wishmas.games.GameDtos.GuessResult;
import com.wishmas.games.GameDtos.Leaderboard;
import com.wishmas.games.GameDtos.Overview;
import com.wishmas.games.GameDtos.Puzzle;
import com.wishmas.games.GameDtos.SpinResult;
import com.wishmas.games.GameDtos.SpinView;
import com.wishmas.games.GameDtos.TriviaSession;
import com.wishmas.games.GameDtos.UpdateSettings;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events/{eventId}")
@Tag(name = "Games", description = "Optional festive activities per event: trivia, emoji guessing, daily challenge, spin wheel (see docs/GAMES_AND_CARDS.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class GameController {

    private final GameService games;
    private final TriviaService trivia;
    private final EmojiService emoji;
    private final DailyChallengeService daily;
    private final SpinWheelService spin;

    public GameController(GameService games, TriviaService trivia, EmojiService emoji, DailyChallengeService daily, SpinWheelService spin) {
        this.games = games;
        this.trivia = trivia;
        this.emoji = emoji;
        this.daily = daily;
        this.spin = spin;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    // ------------------------------------------------------------------ dashboard & settings

    @GetMapping("/activities")
    @Operation(summary = "Activities of this event with their settings and the caller's progress. Participants see enabled ones only")
    public ResponseEntity<Overview> overview(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return noStore(games.overview(eventId, CurrentUser.id(jwt)));
    }

    @PutMapping("/activities/{activity}")
    @Operation(summary = "Organizers: enable/disable and configure one activity")
    public ActivitySettings update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable Activity activity,
            @Valid @RequestBody UpdateSettings request) {
        return games.update(eventId, activity, CurrentUser.id(jwt), request);
    }

    @GetMapping("/activities/trivia/questions")
    @Operation(summary = "Organizers: this event's own trivia questions, with answers")
    public ResponseEntity<List<CustomQuestion>> questions(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return noStore(games.customQuestions(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/activities/trivia/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomQuestion addQuestion(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody CreateQuestion request) {
        return games.addQuestion(eventId, CurrentUser.id(jwt), request);
    }

    @DeleteMapping("/activities/trivia/questions/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuestion(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID questionId) {
        games.deleteQuestion(eventId, questionId, CurrentUser.id(jwt));
    }

    @GetMapping("/games/{activity}/leaderboard")
    @Operation(summary = "Top 20 approved participants for TRIVIA, EMOJI or DAILY_CHALLENGE (when the organizers enabled it)")
    public ResponseEntity<Leaderboard> leaderboard(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable Activity activity) {
        return noStore(games.leaderboard(eventId, activity, CurrentUser.id(jwt)));
    }

    // ------------------------------------------------------------------ trivia

    @GetMapping("/games/trivia/session")
    @Operation(summary = "The caller's running attempt, or 204 when there is none")
    public ResponseEntity<TriviaSession> currentTrivia(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return trivia.current(eventId, CurrentUser.id(jwt))
                .map(GameController::noStore)
                .orElseGet(() -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }

    @PostMapping("/games/trivia/session")
    @Operation(summary = "Start an attempt (or resume the running one). Questions come one at a time, without answers")
    public TriviaSession startTrivia(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return trivia.start(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/games/trivia/session/{sessionId}/answers")
    @Operation(summary = "Answer the current question; the server checks it and keeps the score")
    public AnswerResult answer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID sessionId,
            @Valid @RequestBody AnswerRequest request) {
        return trivia.answer(eventId, sessionId, CurrentUser.id(jwt), request);
    }

    // ------------------------------------------------------------------ emoji

    @GetMapping("/games/emoji")
    public ResponseEntity<EmojiBoard> emojiBoard(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return noStore(emoji.board(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/games/emoji/{puzzleKey}/guesses")
    @Operation(summary = "Guess a puzzle (3 guesses; small typos are accepted)")
    public GuessResult guess(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable String puzzleKey, @Valid @RequestBody GuessRequest request) {
        return emoji.guess(eventId, puzzleKey, CurrentUser.id(jwt), request.guess());
    }

    @PostMapping("/games/emoji/{puzzleKey}/give-up")
    public Puzzle giveUp(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable String puzzleKey) {
        return emoji.giveUp(eventId, puzzleKey, CurrentUser.id(jwt));
    }

    // ------------------------------------------------------------------ daily challenge

    @GetMapping("/games/daily")
    public ResponseEntity<DailyView> daily(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return noStore(daily.today(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/games/daily")
    @Operation(summary = "Complete today's challenge, optionally with a private note (once per day, event time zone)")
    public DailyView completeDaily(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody CompleteRequest request) {
        return daily.complete(eventId, CurrentUser.id(jwt), request.response());
    }

    // ------------------------------------------------------------------ spin wheel

    @GetMapping("/games/spin")
    public ResponseEntity<SpinView> spinView(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return noStore(spin.view(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/games/spin")
    @Operation(summary = "Spin once today; the server draws a festive task (no prizes or points)")
    public SpinResult spin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return spin.spin(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/games/spin/complete")
    public SpinResult completeSpin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return spin.complete(eventId, CurrentUser.id(jwt));
    }
}

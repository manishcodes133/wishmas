package com.wishmas.games;

import com.wishmas.common.exception.ConflictException;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.ActivityAccess.Context;
import com.wishmas.games.GameCatalog.Challenge;
import com.wishmas.games.GameDtos.ChallengeView;
import com.wishmas.games.GameDtos.DailyView;
import com.wishmas.games.GameDtos.DayEntry;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Daily Christmas Challenge: one challenge per event-local day, completed at most once per person.
 * Responses are private to their author; organizers only see how many completed today.
 */
@Service
public class DailyChallengeService {

    private final ActivityAccess access;
    private final GameService games;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    DailyChallengeService(ActivityAccess access, GameService games, JdbcTemplate jdbc, Clock clock) {
        this.access = access;
        this.games = games;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DailyView today(UUID eventId, UUID userId) {
        Context ctx = access.viewer(eventId, userId, Activity.DAILY_CHALLENGE);
        LocalDate today = ctx.today(clock);
        Challenge challenge = GameCatalog.challengeFor(eventId, today);
        List<LocalDate> days = ctx.participant() ? games.completionDates(eventId, userId) : List.of();
        Set<LocalDate> done = new HashSet<>(days);
        String response = ctx.participant() && done.contains(today)
                ? jdbc.queryForObject("select response from daily_challenge_completions where event_id = ? and user_id = ? and challenge_date = ?",
                        String.class, eventId, userId, today)
                : null;
        List<DayEntry> recent = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            LocalDate day = today.minusDays(i);
            recent.add(new DayEntry(day, GameCatalog.challengeFor(eventId, day).title(), done.contains(day)));
        }
        Integer organizerCount = ctx.organizer()
                ? jdbc.queryForObject("select count(*) from daily_challenge_completions where event_id = ? and challenge_date = ?", Integer.class, eventId, today)
                : null;
        return new DailyView(today, new ChallengeView(challenge.key(), challenge.title(), challenge.description()), done.contains(today), response,
                days.size(), GameService.streak(days, today), recent, organizerCount);
    }

    @Transactional
    public DailyView complete(UUID eventId, UUID userId, String response) {
        Context ctx = access.player(eventId, userId, Activity.DAILY_CHALLENGE);
        LocalDate today = ctx.today(clock);
        Challenge challenge = GameCatalog.challengeFor(eventId, today);
        String text = response == null || response.isBlank() ? null : response.strip();
        int inserted = jdbc.update("""
                insert into daily_challenge_completions (event_id, user_id, challenge_date, challenge_key, response)
                values (?, ?, ?, ?, ?) on conflict do nothing
                """, eventId, userId, today, challenge.key(), text);
        if (inserted == 0) {
            throw new ConflictException("You’ve already completed today’s challenge");
        }
        return today(eventId, userId);
    }
}

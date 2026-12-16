package com.wishmas.games;

import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.games.ActivityAccess.Activity;
import com.wishmas.games.ActivityAccess.Context;
import com.wishmas.games.GameCatalog.SpinOutcome;
import com.wishmas.games.GameDtos.Outcome;
import com.wishmas.games.GameDtos.SpinResult;
import com.wishmas.games.GameDtos.SpinView;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Christmas Spin Wheel: one free spin per person and event-local day, drawn by the server. Every
 * outcome is a small festive task; there are no points, prizes, purchases or stakes of any kind.
 */
@Service
public class SpinWheelService {

    private final ActivityAccess access;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    SpinWheelService(ActivityAccess access, JdbcTemplate jdbc, Clock clock) {
        this.access = access;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private static final List<Outcome> OUTCOMES = GameCatalog.SPIN_OUTCOMES.stream().map(o -> new Outcome(o.key(), o.label(), o.description())).toList();

    @Transactional(readOnly = true)
    public SpinView view(UUID eventId, UUID userId) {
        Context ctx = access.viewer(eventId, userId, Activity.SPIN_WHEEL);
        Optional<SpinResult> today = ctx.participant() ? result(ctx, ctx.today(clock)) : Optional.empty();
        return new SpinView(OUTCOMES, today.orElse(null), ctx.participant() && ctx.writable() && today.isEmpty());
    }

    @Transactional
    public SpinResult spin(UUID eventId, UUID userId) {
        Context ctx = access.player(eventId, userId, Activity.SPIN_WHEEL);
        LocalDate today = ctx.today(clock);
        SpinOutcome outcome = GameCatalog.SPIN_OUTCOMES.get(random.nextInt(GameCatalog.SPIN_OUTCOMES.size()));
        int inserted = jdbc.update("insert into spin_results (event_id, user_id, spin_date, outcome_key) values (?, ?, ?, ?) on conflict do nothing",
                eventId, userId, today, outcome.key());
        if (inserted == 0) {
            throw new ConflictException("You’ve already spun today. Come back tomorrow!");
        }
        return result(ctx, today).orElseThrow();
    }

    @Transactional
    public SpinResult complete(UUID eventId, UUID userId) {
        Context ctx = access.player(eventId, userId, Activity.SPIN_WHEEL);
        LocalDate today = ctx.today(clock);
        if (jdbc.update("update spin_results set completed_at = coalesce(completed_at, now()) where event_id = ? and user_id = ? and spin_date = ?",
                eventId, userId, today) == 0) {
            throw new ResourceNotFoundException("Today’s spin");
        }
        return result(ctx, today).orElseThrow();
    }

    private Optional<SpinResult> result(Context ctx, LocalDate day) {
        return jdbc.query("select outcome_key, spun_at, completed_at is not null from spin_results where event_id = ? and user_id = ? and spin_date = ?",
                (rs, i) -> {
                    String key = rs.getString(1);
                    int index = 0;
                    for (int j = 0; j < OUTCOMES.size(); j++) {
                        if (OUTCOMES.get(j).key().equals(key)) {
                            index = j;
                        }
                    }
                    return new SpinResult(index, OUTCOMES.get(index), rs.getObject(2, OffsetDateTime.class).toInstant(), rs.getBoolean(3));
                }, ctx.eventId(), ctx.userId(), day).stream().findFirst();
    }
}

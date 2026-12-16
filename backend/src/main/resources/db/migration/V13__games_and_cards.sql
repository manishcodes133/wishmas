-- Phase 14: Christmas games and digital greeting cards.
--
-- Every activity is optional and off until an organizer enables it for the event (no row = off).
-- Built-in content (trivia sets, emoji puzzles, daily challenges, spin outcomes, card templates) is
-- versioned with the code and referenced here by stable keys; organizers can add their own trivia
-- questions. All scores are computed by the server.

CREATE TABLE event_activities
(
    event_id            uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    activity            text        NOT NULL,
    enabled             boolean     NOT NULL DEFAULT false,
    leaderboard_enabled boolean     NOT NULL DEFAULT true,
    allow_anonymous     boolean     NOT NULL DEFAULT false,
    max_attempts        integer     NOT NULL DEFAULT 3,
    question_count      integer     NOT NULL DEFAULT 10,
    question_sets       text        NOT NULL DEFAULT 'CLASSIC',
    updated_by          uuid        REFERENCES users (id) ON DELETE SET NULL,
    updated_at          timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (event_id, activity),
    CONSTRAINT ck_event_activities_activity CHECK (activity IN ('TRIVIA', 'EMOJI', 'DAILY_CHALLENGE', 'SPIN_WHEEL', 'GREETING_CARDS')),
    CONSTRAINT ck_event_activities_attempts CHECK (max_attempts BETWEEN 1 AND 20),
    CONSTRAINT ck_event_activities_questions CHECK (question_count BETWEEN 3 AND 30),
    CONSTRAINT ck_event_activities_sets CHECK (question_sets ~ '^[A-Z_]+(,[A-Z_]+)*$')
);

-- Organizer-written trivia questions for one event.
CREATE TABLE trivia_questions
(
    id            uuid        PRIMARY KEY,
    event_id      uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    question      text        NOT NULL,
    options       text[]      NOT NULL,
    correct_index integer     NOT NULL,
    created_by    uuid        REFERENCES users (id) ON DELETE SET NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_trivia_questions_question CHECK (char_length(btrim(question)) BETWEEN 5 AND 300),
    CONSTRAINT ck_trivia_questions_options CHECK (cardinality(options) BETWEEN 2 AND 4),
    CONSTRAINT ck_trivia_questions_correct CHECK (correct_index >= 0 AND correct_index < cardinality(options))
);

CREATE INDEX ix_trivia_questions_event ON trivia_questions (event_id);

-- One trivia attempt. The question order is fixed by the server when the attempt starts.
CREATE TABLE trivia_sessions
(
    id            uuid        PRIMARY KEY,
    event_id      uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id       uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    attempt_no    integer     NOT NULL,
    question_keys text[]      NOT NULL,
    status        text        NOT NULL DEFAULT 'IN_PROGRESS',
    score         integer     NOT NULL DEFAULT 0,
    correct_count integer     NOT NULL DEFAULT 0,
    started_at    timestamptz NOT NULL DEFAULT now(),
    completed_at  timestamptz,
    CONSTRAINT uq_trivia_sessions_attempt UNIQUE (event_id, user_id, attempt_no),
    CONSTRAINT ck_trivia_sessions_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_trivia_sessions_score CHECK (score >= 0 AND correct_count >= 0)
);

-- At most one running attempt per person and event.
CREATE UNIQUE INDEX uq_trivia_sessions_running ON trivia_sessions (event_id, user_id) WHERE status = 'IN_PROGRESS';

CREATE TABLE trivia_answers
(
    session_id     uuid        NOT NULL REFERENCES trivia_sessions (id) ON DELETE CASCADE,
    position       integer     NOT NULL,
    question_key   text        NOT NULL,
    chosen_index   integer,
    correct        boolean     NOT NULL,
    points         integer     NOT NULL,
    answered_at    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (session_id, position),
    CONSTRAINT ck_trivia_answers_points CHECK (points >= 0)
);

-- Emoji guessing: one row per person and puzzle.
CREATE TABLE emoji_progress
(
    event_id   uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    puzzle_key text        NOT NULL,
    attempts   integer     NOT NULL DEFAULT 0,
    solved_at  timestamptz,
    gave_up    boolean     NOT NULL DEFAULT false,
    points     integer     NOT NULL DEFAULT 0,
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (event_id, user_id, puzzle_key),
    CONSTRAINT ck_emoji_progress_values CHECK (attempts >= 0 AND points >= 0)
);

-- Daily challenge: one completion per person and event-local day.
CREATE TABLE daily_challenge_completions
(
    event_id       uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id        uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    challenge_date date        NOT NULL,
    challenge_key  text        NOT NULL,
    response       text,
    completed_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (event_id, user_id, challenge_date),
    CONSTRAINT ck_daily_challenge_response CHECK (response IS NULL OR char_length(response) <= 500)
);

-- Spin wheel: one spin per person and event-local day. Outcomes are festive tasks, never prizes.
CREATE TABLE spin_results
(
    event_id     uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id      uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    spin_date    date        NOT NULL,
    outcome_key  text        NOT NULL,
    spun_at      timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    PRIMARY KEY (event_id, user_id, spin_date)
);

CREATE TABLE greeting_cards
(
    id                uuid        PRIMARY KEY,
    event_id          uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    sender_user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipient_user_id uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    template          text        NOT NULL,
    message           text        NOT NULL,
    anonymous         boolean     NOT NULL DEFAULT false,
    status            text        NOT NULL,
    deliver_at        timestamptz NOT NULL,
    delivered_at      timestamptz,
    read_at           timestamptz,
    recipient_removed boolean     NOT NULL DEFAULT false,
    attempts          integer     NOT NULL DEFAULT 0,
    created_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_greeting_cards_status CHECK (status IN ('SCHEDULED', 'DELIVERED', 'CANCELLED')),
    CONSTRAINT ck_greeting_cards_template CHECK (template ~ '^[A-Z_]{2,40}$'),
    CONSTRAINT ck_greeting_cards_message CHECK (char_length(btrim(message)) BETWEEN 1 AND 1000),
    CONSTRAINT ck_greeting_cards_people CHECK (sender_user_id <> recipient_user_id),
    CONSTRAINT ck_greeting_cards_delivered CHECK ((status = 'DELIVERED') = (delivered_at IS NOT NULL))
);

CREATE INDEX ix_greeting_cards_inbox ON greeting_cards (recipient_user_id, event_id, delivered_at DESC) WHERE status = 'DELIVERED';
CREATE INDEX ix_greeting_cards_sent ON greeting_cards (sender_user_id, event_id, created_at DESC);
CREATE INDEX ix_greeting_cards_due ON greeting_cards (deliver_at) WHERE status = 'SCHEDULED';

-- A notification category for games and cards.
ALTER TABLE notifications DROP CONSTRAINT ck_notifications_category;
ALTER TABLE notifications ADD CONSTRAINT ck_notifications_category CHECK (category IN
    ('ACCOUNT', 'INVITATIONS', 'REGISTRATION', 'REMINDERS', 'MATCHING', 'CHAT', 'GIFTS', 'ANNOUNCEMENTS', 'EVENT_UPDATES', 'ACTIVITIES'));
ALTER TABLE notification_category_preferences DROP CONSTRAINT ck_notification_category_preferences_category;
ALTER TABLE notification_category_preferences ADD CONSTRAINT ck_notification_category_preferences_category CHECK (category IN
    ('INVITATIONS', 'REGISTRATION', 'REMINDERS', 'MATCHING', 'CHAT', 'GIFTS', 'ANNOUNCEMENTS', 'EVENT_UPDATES', 'ACTIVITIES'));

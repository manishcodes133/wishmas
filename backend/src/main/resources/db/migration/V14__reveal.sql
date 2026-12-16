-- Phase 15: Guess Your Santa and the final reveal. V1-V13 are untouched.
--
-- The giver -> receiver mapping stays only in matching_assignments (Phase 09) and is never copied
-- here. Guesses store only what the guesser chose; whether a guess was right is computed on read,
-- and only after the reveal, for the guesser alone.

-- Organizer settings for the reveal. No row = the defaults below.
CREATE TABLE reveal_settings
(
    event_id                  uuid        NOT NULL,
    guessing_enabled          boolean     NOT NULL DEFAULT true,
    max_guesses               integer     NOT NULL DEFAULT 1,
    guess_deadline            timestamptz,
    auto_reveal               boolean     NOT NULL DEFAULT true,
    reveal_message            text,
    post_reveal_chat          text        NOT NULL DEFAULT 'READ_ONLY',
    gift_updates_after_reveal boolean     NOT NULL DEFAULT true,
    archive_after_days        integer,
    updated_by                uuid,
    updated_at                timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_reveal_settings PRIMARY KEY (event_id),
    CONSTRAINT fk_reveal_settings_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_reveal_settings_user FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_reveal_settings_guesses CHECK (max_guesses BETWEEN 1 AND 5),
    CONSTRAINT ck_reveal_settings_message CHECK (reveal_message IS NULL OR char_length(reveal_message) <= 1000),
    CONSTRAINT ck_reveal_settings_chat CHECK (post_reveal_chat IN ('READ_ONLY', 'ANONYMOUS', 'IDENTIFIED')),
    CONSTRAINT ck_reveal_settings_archive CHECK (archive_after_days IS NULL OR archive_after_days BETWEEN 1 AND 365)
);

-- One row per revealed event: the idempotency key of the reveal (a second attempt finds it).
CREATE TABLE event_reveals
(
    event_id          uuid        NOT NULL,
    run_id            uuid        NOT NULL,
    trigger           text        NOT NULL,
    revealed_by       uuid,
    revealed_at       timestamptz NOT NULL,
    participant_count integer     NOT NULL,
    archived_at       timestamptz,

    CONSTRAINT pk_event_reveals PRIMARY KEY (event_id),
    CONSTRAINT fk_event_reveals_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_event_reveals_run FOREIGN KEY (run_id) REFERENCES matching_runs (id),
    CONSTRAINT fk_event_reveals_user FOREIGN KEY (revealed_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_event_reveals_trigger CHECK (trigger IN ('SCHEDULED', 'MANUAL')),
    CONSTRAINT ck_event_reveals_count CHECK (participant_count >= 0)
);

CREATE INDEX ix_event_reveals_archive ON event_reveals (revealed_at) WHERE archived_at IS NULL;

-- "Guess your Santa": one row per guess, tied to the matching run it was made against.
CREATE TABLE santa_guesses
(
    id              uuid        NOT NULL,
    event_id        uuid        NOT NULL,
    run_id          uuid        NOT NULL,
    guesser_user_id uuid        NOT NULL,
    guessed_user_id uuid        NOT NULL,
    attempt_no      integer     NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_santa_guesses PRIMARY KEY (id),
    CONSTRAINT fk_santa_guesses_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_santa_guesses_run FOREIGN KEY (run_id) REFERENCES matching_runs (id),
    CONSTRAINT fk_santa_guesses_guesser FOREIGN KEY (guesser_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_santa_guesses_guessed FOREIGN KEY (guessed_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_santa_guesses_attempt UNIQUE (run_id, guesser_user_id, attempt_no),
    CONSTRAINT uq_santa_guesses_choice UNIQUE (run_id, guesser_user_id, guessed_user_id),
    CONSTRAINT ck_santa_guesses_not_self CHECK (guesser_user_id <> guessed_user_id),
    CONSTRAINT ck_santa_guesses_attempt CHECK (attempt_no BETWEEN 1 AND 5)
);

CREATE INDEX ix_santa_guesses_event ON santa_guesses (event_id, run_id);

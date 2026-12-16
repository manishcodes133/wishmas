-- V6: Event participants (Phase 07). V1-V5 are untouched.

-- Shareable join link: only the SHA-256 hash of the token is stored. NULL = no link (disabled).
ALTER TABLE events
    ADD COLUMN join_link_token_hash text,
    ADD COLUMN join_link_created_at timestamptz,
    ADD CONSTRAINT ck_events_join_link CHECK ((join_link_token_hash IS NULL) = (join_link_created_at IS NULL));

CREATE UNIQUE INDEX uq_events_join_link_token ON events (join_link_token_hash) WHERE join_link_token_hash IS NOT NULL;

CREATE TABLE event_participants
(
    id                      uuid        NOT NULL,
    event_id                uuid        NOT NULL,
    user_id                 uuid        NOT NULL,
    status                  text        NOT NULL,
    source                  text        NOT NULL,
    registered_at           timestamptz NOT NULL,
    approved_at             timestamptz,
    rejected_at             timestamptz,
    withdrawn_at            timestamptz,
    removed_at              timestamptz,
    decided_by_user_id      uuid,
    decision_reason         text,
    onboarding_completed_at timestamptz,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    version                 bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_event_participants PRIMARY KEY (id),
    CONSTRAINT fk_event_participants_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_event_participants_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_event_participants_decided_by FOREIGN KEY (decided_by_user_id) REFERENCES users (id),
    -- One row per person per event: re-joining after withdrawing reuses it, so duplicates are impossible.
    CONSTRAINT uq_event_participants_event_user UNIQUE (event_id, user_id),
    CONSTRAINT ck_event_participants_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'WITHDRAWN', 'REMOVED')),
    CONSTRAINT ck_event_participants_source CHECK (source IN ('SELF', 'LINK', 'ORGANIZER')),
    CONSTRAINT ck_event_participants_approved CHECK (status <> 'APPROVED' OR approved_at IS NOT NULL),
    CONSTRAINT ck_event_participants_rejected CHECK (status <> 'REJECTED' OR rejected_at IS NOT NULL),
    CONSTRAINT ck_event_participants_withdrawn CHECK (status <> 'WITHDRAWN' OR withdrawn_at IS NOT NULL),
    CONSTRAINT ck_event_participants_removed CHECK (status <> 'REMOVED' OR removed_at IS NOT NULL),
    CONSTRAINT ck_event_participants_reason CHECK (decision_reason IS NULL OR char_length(decision_reason) <= 500)
);

CREATE INDEX ix_event_participants_event_status ON event_participants (event_id, status);
CREATE INDEX ix_event_participants_user ON event_participants (user_id, status);

CREATE TRIGGER trg_event_participants_updated_at
    BEFORE UPDATE ON event_participants
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Append-only record of participant management actions (joined, approved, rejected, removed, ...).
CREATE TABLE event_participant_actions
(
    id             uuid        NOT NULL,
    event_id       uuid        NOT NULL,
    participant_id uuid        NOT NULL,
    action         text        NOT NULL,
    actor_user_id  uuid,
    reason         text,
    occurred_at    timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_event_participant_actions PRIMARY KEY (id),
    CONSTRAINT fk_event_participant_actions_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_event_participant_actions_participant FOREIGN KEY (participant_id) REFERENCES event_participants (id),
    CONSTRAINT fk_event_participant_actions_actor FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CONSTRAINT ck_event_participant_actions_action CHECK (action IN
        ('JOINED', 'REQUESTED', 'ADDED', 'APPROVED', 'REJECTED', 'WITHDREW', 'REMOVED', 'ONBOARDED'))
);

CREATE INDEX ix_event_participant_actions_event ON event_participant_actions (event_id, occurred_at DESC);

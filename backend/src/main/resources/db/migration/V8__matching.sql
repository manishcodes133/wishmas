-- V8: Secret Santa matching (Phase 09). V1-V7 are untouched.
--
-- Assignment privacy: the full giver -> receiver mapping lives only in matching_assignments and is
-- read by a single restricted service. Audit rows never contain pairs.

CREATE TABLE matching_configurations
(
    event_id                  uuid        NOT NULL,
    prevent_reciprocal_pairs  boolean     NOT NULL DEFAULT true,
    use_historical_exclusions boolean     NOT NULL DEFAULT false,
    updated_by_user_id        uuid,
    created_at                timestamptz NOT NULL DEFAULT now(),
    updated_at                timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_matching_configurations PRIMARY KEY (event_id),
    CONSTRAINT fk_matching_configurations_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_matching_configurations_user FOREIGN KEY (updated_by_user_id) REFERENCES users (id)
);

CREATE TRIGGER trg_matching_configurations_updated_at
    BEFORE UPDATE ON matching_configurations
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- "giver may not be assigned receiver". mutual = the reverse is excluded too.
CREATE TABLE matching_exclusions
(
    id                 uuid        NOT NULL,
    event_id           uuid        NOT NULL,
    giver_user_id      uuid        NOT NULL,
    receiver_user_id   uuid        NOT NULL,
    mutual             boolean     NOT NULL DEFAULT true,
    reason             text,
    created_by_user_id uuid        NOT NULL,
    created_at         timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_matching_exclusions PRIMARY KEY (id),
    CONSTRAINT fk_matching_exclusions_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_matching_exclusions_giver FOREIGN KEY (giver_user_id) REFERENCES users (id),
    CONSTRAINT fk_matching_exclusions_receiver FOREIGN KEY (receiver_user_id) REFERENCES users (id),
    CONSTRAINT fk_matching_exclusions_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id),
    CONSTRAINT uq_matching_exclusions_pair UNIQUE (event_id, giver_user_id, receiver_user_id),
    CONSTRAINT ck_matching_exclusions_distinct CHECK (giver_user_id <> receiver_user_id),
    CONSTRAINT ck_matching_exclusions_reason CHECK (reason IS NULL OR char_length(reason) <= 200)
);

CREATE INDEX ix_matching_exclusions_event ON matching_exclusions (event_id);

-- One row per execution. Exactly one active (not superseded) run per event.
CREATE TABLE matching_runs
(
    id                  uuid        NOT NULL,
    event_id            uuid        NOT NULL,
    run_number          integer     NOT NULL,
    participant_count   integer     NOT NULL,
    exclusion_count     integer     NOT NULL,
    executed_by_user_id uuid        NOT NULL,
    executed_at         timestamptz NOT NULL,
    reason              text,
    superseded_at       timestamptz,

    CONSTRAINT pk_matching_runs PRIMARY KEY (id),
    CONSTRAINT fk_matching_runs_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_matching_runs_user FOREIGN KEY (executed_by_user_id) REFERENCES users (id),
    CONSTRAINT uq_matching_runs_number UNIQUE (event_id, run_number),
    CONSTRAINT ck_matching_runs_count CHECK (participant_count >= 2),
    CONSTRAINT ck_matching_runs_rematch_reason CHECK (run_number = 1 OR reason IS NOT NULL)
);

CREATE UNIQUE INDEX uq_matching_runs_active ON matching_runs (event_id) WHERE superseded_at IS NULL;

CREATE TABLE matching_assignments
(
    id               uuid        NOT NULL,
    run_id           uuid        NOT NULL,
    event_id         uuid        NOT NULL,
    giver_user_id    uuid        NOT NULL,
    receiver_user_id uuid        NOT NULL,
    active           boolean     NOT NULL DEFAULT true,
    created_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_matching_assignments PRIMARY KEY (id),
    CONSTRAINT fk_matching_assignments_run FOREIGN KEY (run_id) REFERENCES matching_runs (id),
    CONSTRAINT fk_matching_assignments_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_matching_assignments_giver FOREIGN KEY (giver_user_id) REFERENCES users (id),
    CONSTRAINT fk_matching_assignments_receiver FOREIGN KEY (receiver_user_id) REFERENCES users (id),
    -- A valid derangement: one recipient per giver, one giver per recipient, nobody draws themselves.
    CONSTRAINT uq_matching_assignments_giver UNIQUE (run_id, giver_user_id),
    CONSTRAINT uq_matching_assignments_receiver UNIQUE (run_id, receiver_user_id),
    CONSTRAINT ck_matching_assignments_not_self CHECK (giver_user_id <> receiver_user_id)
);

CREATE UNIQUE INDEX uq_matching_assignments_active_giver ON matching_assignments (event_id, giver_user_id) WHERE active;
CREATE UNIQUE INDEX uq_matching_assignments_active_receiver ON matching_assignments (event_id, receiver_user_id) WHERE active;

-- Who did what, without assignment pairs.
CREATE TABLE matching_audit
(
    id            uuid        NOT NULL,
    event_id      uuid        NOT NULL,
    run_id        uuid,
    action        text        NOT NULL,
    actor_user_id uuid,
    details       text,
    occurred_at   timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_matching_audit PRIMARY KEY (id),
    CONSTRAINT fk_matching_audit_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_matching_audit_run FOREIGN KEY (run_id) REFERENCES matching_runs (id),
    CONSTRAINT fk_matching_audit_actor FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CONSTRAINT ck_matching_audit_action CHECK (action IN
        ('CONFIGURATION_UPDATED', 'EXCLUSION_ADDED', 'EXCLUSION_REMOVED', 'VALIDATED', 'EXECUTED', 'REMATCHED', 'EXECUTION_FAILED'))
);

CREATE INDEX ix_matching_audit_event ON matching_audit (event_id, occurred_at DESC);

-- V5: Events (Phase 06). V1-V4 are untouched.
--
-- All timestamps are UTC instants (timestamptz). The event's IANA time zone is stored alongside so
-- local times can be shown and edited exactly as the organizer entered them.
CREATE TABLE events
(
    id                                    uuid          NOT NULL,
    organization_id                       uuid          NOT NULL,
    created_by_user_id                    uuid          NOT NULL,
    name                                  text          NOT NULL,
    slug                                  text          NOT NULL,
    description                           text,
    event_type                            text          NOT NULL,
    cover_image_url                       text,
    custom_message                        text,
    time_zone                             text          NOT NULL,
    status                                text          NOT NULL DEFAULT 'DRAFT',

    -- Suggested gift budget (never a payment).
    has_budget_limit                      boolean       NOT NULL DEFAULT false,
    minimum_budget                        numeric(10, 2),
    maximum_budget                        numeric(10, 2),
    currency                              char(3),

    registration_opens_at                 timestamptz,
    registration_closes_at                timestamptz,
    participant_limit                     integer,
    minimum_participants                  integer       NOT NULL DEFAULT 3,
    allow_self_registration               boolean       NOT NULL DEFAULT true,
    require_organizer_approval            boolean       NOT NULL DEFAULT false,
    allow_late_registration               boolean       NOT NULL DEFAULT false,
    allow_member_withdrawal               boolean       NOT NULL DEFAULT true,

    matching_scheduled_at                 timestamptz,
    gift_purchase_deadline                timestamptz,
    gift_exchange_at                      timestamptz,
    reveal_scheduled_at                   timestamptz,

    -- Settings for later phases (wishlists, chat); stored now, enforced when those features exist.
    require_wishlist                      boolean       NOT NULL DEFAULT false,
    allow_anonymous_chat                  boolean       NOT NULL DEFAULT true,
    allow_wishlist_updates_after_matching boolean       NOT NULL DEFAULT true,

    published_at                          timestamptz,
    cancelled_at                          timestamptz,
    cancelled_by_user_id                  uuid,
    cancellation_reason                   text,
    created_at                            timestamptz   NOT NULL,
    updated_at                            timestamptz   NOT NULL,
    version                               bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_events PRIMARY KEY (id),
    CONSTRAINT fk_events_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_events_created_by FOREIGN KEY (created_by_user_id) REFERENCES users (id),
    CONSTRAINT fk_events_cancelled_by FOREIGN KEY (cancelled_by_user_id) REFERENCES users (id),
    CONSTRAINT uq_events_org_slug UNIQUE (organization_id, slug),
    CONSTRAINT ck_events_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$' AND char_length(slug) BETWEEN 3 AND 64),
    CONSTRAINT ck_events_name_length CHECK (char_length(btrim(name)) BETWEEN 3 AND 120),
    CONSTRAINT ck_events_type CHECK (event_type IN ('SECRET_SANTA', 'GIFT_EXCHANGE', 'CHRISTMAS_CELEBRATION', 'CUSTOM')),
    CONSTRAINT ck_events_status CHECK (status IN ('DRAFT', 'UPCOMING', 'REGISTRATION_OPEN', 'REGISTRATION_CLOSED', 'MATCHING',
                                                  'ACTIVE', 'REVEAL_PENDING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_events_budget CHECK (
        (NOT has_budget_limit AND minimum_budget IS NULL AND maximum_budget IS NULL AND currency IS NULL)
        OR (has_budget_limit AND maximum_budget IS NOT NULL AND currency ~ '^[A-Z]{3}$'
            AND maximum_budget >= 0 AND maximum_budget <= 1000000
            AND (minimum_budget IS NULL OR (minimum_budget >= 0 AND minimum_budget <= maximum_budget)))),
    CONSTRAINT ck_events_participants CHECK (
        minimum_participants BETWEEN 2 AND 10000
        AND (participant_limit IS NULL OR (participant_limit BETWEEN 2 AND 10000 AND participant_limit >= minimum_participants))),
    CONSTRAINT ck_events_registration_window CHECK (
        registration_opens_at IS NULL OR registration_closes_at IS NULL OR registration_closes_at > registration_opens_at),
    CONSTRAINT ck_events_reveal_after_exchange CHECK (
        reveal_scheduled_at IS NULL OR gift_exchange_at IS NULL OR reveal_scheduled_at >= gift_exchange_at),
    CONSTRAINT ck_events_cancellation CHECK (
        (status = 'CANCELLED') = (cancelled_at IS NOT NULL AND cancellation_reason IS NOT NULL)),
    CONSTRAINT ck_events_published CHECK (status = 'DRAFT' OR published_at IS NOT NULL OR status = 'CANCELLED')
);

CREATE INDEX ix_events_org_created ON events (organization_id, created_at DESC, id);
CREATE INDEX ix_events_status ON events (status);
CREATE INDEX ix_events_type ON events (event_type);
-- The scheduler's two queries: "upcoming events whose registration should open" and "open events whose registration should close".
CREATE INDEX ix_events_registration_opens ON events (registration_opens_at) WHERE status = 'UPCOMING';
CREATE INDEX ix_events_registration_closes ON events (registration_closes_at) WHERE status = 'REGISTRATION_OPEN';
CREATE INDEX ix_events_matching_at ON events (matching_scheduled_at);
CREATE INDEX ix_events_reveal_at ON events (reveal_scheduled_at);

CREATE TRIGGER trg_events_updated_at
    BEFORE UPDATE ON events
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Append-only lifecycle history: who (or the scheduler, actor NULL) moved an event from which status to which, and why.
CREATE TABLE event_status_changes
(
    id             uuid        NOT NULL,
    event_id       uuid        NOT NULL,
    from_status    text,
    to_status      text        NOT NULL,
    actor_user_id  uuid,
    reason         text,
    override_used  boolean     NOT NULL DEFAULT false,
    occurred_at    timestamptz NOT NULL,
    CONSTRAINT pk_event_status_changes PRIMARY KEY (id),
    CONSTRAINT fk_event_status_changes_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_event_status_changes_actor FOREIGN KEY (actor_user_id) REFERENCES users (id)
);

CREATE INDEX ix_event_status_changes_event ON event_status_changes (event_id, occurred_at DESC);

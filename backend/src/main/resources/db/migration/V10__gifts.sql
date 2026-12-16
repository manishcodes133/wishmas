-- V10: gift tracking (Phase 11). V1-V9 are untouched.
--
-- One gift record per matching assignment, owned by the Santa. Its details are never shown to the
-- recipient before the reveal, and organizers only ever see aggregate counts by status.

CREATE TABLE gifts
(
    id                       uuid          NOT NULL,
    event_id                 uuid          NOT NULL,
    assignment_id            uuid          NOT NULL,
    giver_participant_id     uuid          NOT NULL,
    recipient_participant_id uuid          NOT NULL,
    giver_user_id            uuid          NOT NULL,
    wishlist_item_id         uuid,
    name                     text,
    description              text,
    estimated_price          numeric(10, 2),
    currency                 char(3),
    product_url              text,
    status                   text          NOT NULL DEFAULT 'NOT_STARTED',
    private_notes            text,
    status_changed_at        timestamptz   NOT NULL DEFAULT now(),
    received_confirmed_at    timestamptz,
    created_at               timestamptz   NOT NULL DEFAULT now(),
    updated_at               timestamptz   NOT NULL DEFAULT now(),
    version                  bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_gifts PRIMARY KEY (id),
    CONSTRAINT fk_gifts_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_gifts_assignment FOREIGN KEY (assignment_id) REFERENCES matching_assignments (id),
    CONSTRAINT fk_gifts_giver_participant FOREIGN KEY (giver_participant_id) REFERENCES event_participants (id),
    CONSTRAINT fk_gifts_recipient_participant FOREIGN KEY (recipient_participant_id) REFERENCES event_participants (id),
    CONSTRAINT fk_gifts_giver_user FOREIGN KEY (giver_user_id) REFERENCES users (id),
    CONSTRAINT fk_gifts_wishlist_item FOREIGN KEY (wishlist_item_id) REFERENCES wishlist_items (id),
    CONSTRAINT uq_gifts_assignment UNIQUE (assignment_id),
    CONSTRAINT ck_gifts_participants CHECK (giver_participant_id <> recipient_participant_id),
    CONSTRAINT ck_gifts_status CHECK (status IN ('NOT_STARTED', 'PLANNING', 'SELECTED', 'PURCHASED', 'SHIPPED', 'DELIVERED', 'EXCHANGED')),
    -- From SELECTED on, the Santa has decided what the gift is.
    CONSTRAINT ck_gifts_named CHECK (status IN ('NOT_STARTED', 'PLANNING') OR name IS NOT NULL),
    CONSTRAINT ck_gifts_lengths CHECK (
        (name IS NULL OR char_length(btrim(name)) BETWEEN 1 AND 150)
        AND coalesce(char_length(description), 0) <= 1000
        AND coalesce(char_length(private_notes), 0) <= 1000
        AND coalesce(char_length(product_url), 0) <= 2000),
    CONSTRAINT ck_gifts_product_url CHECK (product_url IS NULL OR product_url ~* '^https?://'),
    CONSTRAINT ck_gifts_price CHECK (
        (estimated_price IS NULL AND currency IS NULL)
        OR (estimated_price BETWEEN 0 AND 1000000 AND currency ~ '^[A-Z]{3}$'))
);

CREATE INDEX ix_gifts_event_status ON gifts (event_id, status);
CREATE INDEX ix_gifts_giver ON gifts (giver_user_id);

CREATE TRIGGER trg_gifts_updated_at
    BEFORE UPDATE ON gifts
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

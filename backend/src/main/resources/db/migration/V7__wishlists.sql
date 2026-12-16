-- V7: Event wishlists (Phase 08). V1-V6 are untouched.
--
-- One wishlist per participant per event. Contents are private: only the owner and (after matching)
-- their assigned Secret Santa may read them; organizers see completion status only, unless the owner
-- chooses SANTA_AND_ORGANIZERS visibility.

CREATE TABLE event_wishlists
(
    id             uuid        NOT NULL,
    event_id       uuid        NOT NULL,
    participant_id uuid        NOT NULL,
    user_id        uuid        NOT NULL,
    title          text        NOT NULL,
    introduction   text,
    preferences    text,
    clothing_size  text,
    gift_notes     text,
    visibility     text        NOT NULL DEFAULT 'SANTA_ONLY',
    completed_at   timestamptz,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    version        bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_event_wishlists PRIMARY KEY (id),
    CONSTRAINT fk_event_wishlists_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_event_wishlists_participant FOREIGN KEY (participant_id) REFERENCES event_participants (id),
    CONSTRAINT fk_event_wishlists_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_event_wishlists_participant UNIQUE (participant_id),
    CONSTRAINT uq_event_wishlists_event_user UNIQUE (event_id, user_id),
    CONSTRAINT ck_event_wishlists_title CHECK (char_length(btrim(title)) BETWEEN 1 AND 120),
    CONSTRAINT ck_event_wishlists_lengths CHECK (
        coalesce(char_length(introduction), 0) <= 1000 AND coalesce(char_length(preferences), 0) <= 1000
        AND coalesce(char_length(clothing_size), 0) <= 100 AND coalesce(char_length(gift_notes), 0) <= 1000),
    CONSTRAINT ck_event_wishlists_visibility CHECK (visibility IN ('SANTA_ONLY', 'SANTA_AND_ORGANIZERS'))
);

CREATE TRIGGER trg_event_wishlists_updated_at
    BEFORE UPDATE ON event_wishlists
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE wishlist_items
(
    id              uuid          NOT NULL,
    wishlist_id     uuid          NOT NULL,
    product_name    text          NOT NULL,
    description     text,
    product_url     text,
    image_url       text,
    estimated_price numeric(10, 2),
    currency        char(3),
    category        text,
    priority        text          NOT NULL DEFAULT 'MEDIUM',
    notes           text,
    position        integer       NOT NULL,
    status          text          NOT NULL DEFAULT 'ACTIVE',
    created_at      timestamptz   NOT NULL DEFAULT now(),
    updated_at      timestamptz   NOT NULL DEFAULT now(),
    version         bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_wishlist_items PRIMARY KEY (id),
    CONSTRAINT fk_wishlist_items_wishlist FOREIGN KEY (wishlist_id) REFERENCES event_wishlists (id),
    CONSTRAINT ck_wishlist_items_name CHECK (char_length(btrim(product_name)) BETWEEN 1 AND 150),
    CONSTRAINT ck_wishlist_items_lengths CHECK (
        coalesce(char_length(description), 0) <= 1000 AND coalesce(char_length(notes), 0) <= 500
        AND coalesce(char_length(category), 0) <= 60
        AND coalesce(char_length(product_url), 0) <= 2000 AND coalesce(char_length(image_url), 0) <= 2000),
    -- Links are references only: http(s) and nothing else (no javascript:, data:, file: ...).
    CONSTRAINT ck_wishlist_items_product_url CHECK (product_url IS NULL OR product_url ~* '^https?://'),
    CONSTRAINT ck_wishlist_items_image_url CHECK (image_url IS NULL OR image_url ~* '^https://'),
    CONSTRAINT ck_wishlist_items_price CHECK (
        (estimated_price IS NULL AND currency IS NULL)
        OR (estimated_price BETWEEN 0 AND 1000000 AND currency ~ '^[A-Z]{3}$')),
    CONSTRAINT ck_wishlist_items_priority CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT ck_wishlist_items_status CHECK (status IN ('ACTIVE', 'PURCHASED', 'REMOVED')),
    CONSTRAINT ck_wishlist_items_position CHECK (position >= 0)
);

CREATE INDEX ix_wishlist_items_wishlist ON wishlist_items (wishlist_id, position) WHERE status <> 'REMOVED';

CREATE TRIGGER trg_wishlist_items_updated_at
    BEFORE UPDATE ON wishlist_items
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

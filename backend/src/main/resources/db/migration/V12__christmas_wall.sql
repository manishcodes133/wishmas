-- Phase 13: Christmas Wall and event announcements.
--
-- Posts, comments, likes and reports are scoped to one event. Anonymous posts and comments keep the
-- author's user id for ownership, rate limiting and deletion; the API never returns it for them.
-- Uploaded images live in object storage (only the generated key is stored here) after being decoded
-- and re-encoded by the server.

ALTER TABLE events
    ADD COLUMN wall_enabled               boolean NOT NULL DEFAULT true,
    ADD COLUMN allow_anonymous_wall_posts boolean NOT NULL DEFAULT false;

CREATE TABLE wall_posts
(
    id                 uuid        PRIMARY KEY,
    event_id           uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    author_user_id     uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type               text        NOT NULL,
    anonymous          boolean     NOT NULL DEFAULT false,
    title              text,
    body               text        NOT NULL DEFAULT '',
    image_key          text        UNIQUE,
    image_content_type text,
    image_width        integer,
    image_height       integer,
    image_bytes        integer,
    status             text        NOT NULL DEFAULT 'VISIBLE',
    moderated_at       timestamptz,
    moderated_by       uuid        REFERENCES users (id) ON DELETE SET NULL,
    pinned_at          timestamptz,
    archived_at        timestamptz,
    edited_at          timestamptz,
    created_at         timestamptz NOT NULL DEFAULT clock_timestamp(),
    updated_at         timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT ck_wall_posts_type CHECK (type IN ('TEXT', 'IMAGE', 'ANNOUNCEMENT')),
    CONSTRAINT ck_wall_posts_status CHECK (status IN ('VISIBLE', 'HIDDEN')),
    CONSTRAINT ck_wall_posts_lengths CHECK (char_length(body) <= 2000 AND (title IS NULL OR char_length(title) BETWEEN 1 AND 120)),
    -- Announcements: titled, never anonymous. Only they can be pinned or archived.
    CONSTRAINT ck_wall_posts_announcement CHECK (type = 'ANNOUNCEMENT' OR (title IS NULL AND pinned_at IS NULL AND archived_at IS NULL)),
    CONSTRAINT ck_wall_posts_announcement_named CHECK (type <> 'ANNOUNCEMENT' OR (title IS NOT NULL AND NOT anonymous)),
    CONSTRAINT ck_wall_posts_text CHECK (type <> 'TEXT' OR (image_key IS NULL AND char_length(btrim(body)) > 0)),
    CONSTRAINT ck_wall_posts_image CHECK (type <> 'IMAGE' OR image_key IS NOT NULL),
    CONSTRAINT ck_wall_posts_image_meta CHECK (
        (image_key IS NULL AND image_content_type IS NULL AND image_width IS NULL AND image_height IS NULL AND image_bytes IS NULL)
        OR (image_key ~ '^[a-z0-9/-]{1,200}$'
            AND image_content_type IN ('image/jpeg', 'image/png')
            AND image_width BETWEEN 1 AND 4096 AND image_height BETWEEN 1 AND 4096
            AND image_bytes BETWEEN 1 AND 5242880))
);

-- Feed: newest first, cursor on (created_at, id).
CREATE INDEX ix_wall_posts_feed ON wall_posts (event_id, created_at DESC, id DESC) WHERE status = 'VISIBLE';
CREATE INDEX ix_wall_posts_pinned ON wall_posts (event_id) WHERE pinned_at IS NOT NULL;
CREATE INDEX ix_wall_posts_author ON wall_posts (author_user_id);

CREATE TABLE wall_comments
(
    id             uuid        PRIMARY KEY,
    post_id        uuid        NOT NULL REFERENCES wall_posts (id) ON DELETE CASCADE,
    event_id       uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    author_user_id uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    anonymous      boolean     NOT NULL DEFAULT false,
    body           text        NOT NULL,
    status         text        NOT NULL DEFAULT 'VISIBLE',
    moderated_at   timestamptz,
    moderated_by   uuid        REFERENCES users (id) ON DELETE SET NULL,
    created_at     timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT ck_wall_comments_status CHECK (status IN ('VISIBLE', 'HIDDEN')),
    CONSTRAINT ck_wall_comments_body CHECK (char_length(btrim(body)) > 0 AND char_length(body) <= 1000)
);

CREATE INDEX ix_wall_comments_post ON wall_comments (post_id, created_at, id);
CREATE INDEX ix_wall_comments_author ON wall_comments (author_user_id);

CREATE TABLE wall_likes
(
    post_id    uuid        NOT NULL REFERENCES wall_posts (id) ON DELETE CASCADE,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (post_id, user_id)
);

CREATE INDEX ix_wall_likes_user ON wall_likes (user_id);

CREATE TABLE wall_reports
(
    id               uuid        PRIMARY KEY,
    event_id         uuid        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    post_id          uuid        REFERENCES wall_posts (id) ON DELETE CASCADE,
    comment_id       uuid        REFERENCES wall_comments (id) ON DELETE CASCADE,
    reporter_user_id uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    reason           text        NOT NULL,
    details          text,
    status           text        NOT NULL DEFAULT 'OPEN',
    resolved_by      uuid        REFERENCES users (id) ON DELETE SET NULL,
    resolved_at      timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_wall_reports_target CHECK ((post_id IS NULL) <> (comment_id IS NULL)),
    CONSTRAINT ck_wall_reports_reason CHECK (reason IN ('HARASSMENT', 'INAPPROPRIATE', 'SPAM', 'IDENTITY', 'OTHER')),
    CONSTRAINT ck_wall_reports_status CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
    CONSTRAINT ck_wall_reports_details CHECK (details IS NULL OR char_length(details) <= 500)
);

-- One report per person and item.
CREATE UNIQUE INDEX uq_wall_reports_post ON wall_reports (post_id, reporter_user_id) WHERE post_id IS NOT NULL;
CREATE UNIQUE INDEX uq_wall_reports_comment ON wall_reports (comment_id, reporter_user_id) WHERE comment_id IS NOT NULL;
CREATE INDEX ix_wall_reports_open ON wall_reports (event_id) WHERE status = 'OPEN';

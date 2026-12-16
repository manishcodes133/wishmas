-- V11: notifications, delivery tracking, preferences and reminders (Phase 12). V1-V10 are untouched.
--
-- Reliability model: a notification and its delivery rows are written in the SAME transaction as the
-- business change that caused it (transactional outbox). Workers claim due rows with
-- FOR UPDATE SKIP LOCKED plus a lease (locked_until), so several backend instances never deliver the
-- same row twice and a crashed worker's rows are picked up again after the lease expires.

CREATE TABLE notifications
(
    id              uuid        NOT NULL,
    user_id         uuid        NOT NULL,
    type            text        NOT NULL,
    category        text        NOT NULL,
    title           text        NOT NULL,
    body            text        NOT NULL,
    link            text,
    event_id        uuid,
    in_app          boolean     NOT NULL DEFAULT true,
    -- Idempotency: the same logical notification is stored once per user.
    dedupe_key      text,
    -- Collapsing: while unread, a newer notification with the same key replaces the older one (chat).
    collapse_key    text,
    read_at         timestamptz,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT uq_notifications_dedupe UNIQUE (user_id, dedupe_key),
    CONSTRAINT ck_notifications_category CHECK (category IN
        ('ACCOUNT', 'INVITATIONS', 'REGISTRATION', 'REMINDERS', 'MATCHING', 'CHAT', 'GIFTS', 'ANNOUNCEMENTS', 'EVENT_UPDATES')),
    CONSTRAINT ck_notifications_lengths CHECK (
        char_length(title) BETWEEN 1 AND 200 AND char_length(body) <= 2000 AND coalesce(char_length(link), 0) <= 500),
    -- Links are app-relative paths only; the e-mail renderer prefixes the configured frontend URL.
    CONSTRAINT ck_notifications_link CHECK (link IS NULL OR (link LIKE '/%' AND link NOT LIKE '//%'))
);

CREATE INDEX ix_notifications_user_created ON notifications (user_id, created_at DESC) WHERE in_app;
CREATE INDEX ix_notifications_user_unread ON notifications (user_id) WHERE in_app AND read_at IS NULL;
CREATE UNIQUE INDEX uq_notifications_collapse_unread ON notifications (user_id, collapse_key)
    WHERE collapse_key IS NOT NULL AND read_at IS NULL;

CREATE TRIGGER trg_notifications_updated_at
    BEFORE UPDATE ON notifications
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- One row per notification and channel: what happened to it, retries included.
CREATE TABLE notification_deliveries
(
    id              uuid        NOT NULL,
    notification_id uuid        NOT NULL,
    channel         text        NOT NULL,
    status          text        NOT NULL,
    attempts        integer     NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    locked_until    timestamptz,
    last_error      text,
    sent_at         timestamptz,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_notification_deliveries PRIMARY KEY (id),
    CONSTRAINT fk_notification_deliveries_notification FOREIGN KEY (notification_id) REFERENCES notifications (id) ON DELETE CASCADE,
    CONSTRAINT uq_notification_deliveries_channel UNIQUE (notification_id, channel),
    CONSTRAINT ck_notification_deliveries_channel CHECK (channel IN ('IN_APP', 'EMAIL')),
    CONSTRAINT ck_notification_deliveries_status CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED', 'SKIPPED', 'CANCELLED')),
    CONSTRAINT ck_notification_deliveries_attempts CHECK (attempts >= 0),
    CONSTRAINT ck_notification_deliveries_error CHECK (last_error IS NULL OR char_length(last_error) <= 300)
);

CREATE INDEX ix_notification_deliveries_due ON notification_deliveries (next_attempt_at)
    WHERE status IN ('PENDING', 'SENDING');

CREATE TRIGGER trg_notification_deliveries_updated_at
    BEFORE UPDATE ON notification_deliveries
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE notification_preferences
(
    user_id            uuid        NOT NULL,
    email_enabled      boolean     NOT NULL DEFAULT true,
    in_app_enabled     boolean     NOT NULL DEFAULT true,
    reminder_frequency text        NOT NULL DEFAULT 'NORMAL',
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_notification_preferences PRIMARY KEY (user_id),
    CONSTRAINT fk_notification_preferences_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_notification_preferences_frequency CHECK (reminder_frequency IN ('NORMAL', 'MINIMAL', 'OFF'))
);

CREATE TRIGGER trg_notification_preferences_updated_at
    BEFORE UPDATE ON notification_preferences
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Per-category overrides; a missing row means "on" for both channels.
CREATE TABLE notification_category_preferences
(
    user_id        uuid    NOT NULL,
    category       text    NOT NULL,
    email_enabled  boolean NOT NULL DEFAULT true,
    in_app_enabled boolean NOT NULL DEFAULT true,

    CONSTRAINT pk_notification_category_preferences PRIMARY KEY (user_id, category),
    CONSTRAINT fk_notification_category_preferences_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_notification_category_preferences_category CHECK (category IN
        ('INVITATIONS', 'REGISTRATION', 'REMINDERS', 'MATCHING', 'CHAT', 'GIFTS', 'ANNOUNCEMENTS', 'EVENT_UPDATES'))
);

-- Persistent reminder schedule, derived from event dates and kept in sync by the reminder planner.
CREATE TABLE reminder_schedules
(
    id               uuid        NOT NULL,
    event_id         uuid        NOT NULL,
    type             text        NOT NULL,
    due_at           timestamptz NOT NULL,
    -- The moment the reminder is about (deadline); a reminder is never sent after it.
    target_at        timestamptz NOT NULL,
    final_occurrence boolean     NOT NULL DEFAULT true,
    status           text        NOT NULL DEFAULT 'SCHEDULED',
    attempts         integer     NOT NULL DEFAULT 0,
    locked_until     timestamptz,
    last_error       text,
    recipients       integer,
    processed_at     timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_reminder_schedules PRIMARY KEY (id),
    CONSTRAINT fk_reminder_schedules_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT uq_reminder_schedules_occurrence UNIQUE (event_id, type, due_at),
    CONSTRAINT ck_reminder_schedules_type CHECK (type IN
        ('EVENT_INVITATION', 'REGISTRATION_CLOSING', 'WISHLIST_INCOMPLETE', 'GIFT_DEADLINE', 'GIFT_EXCHANGE')),
    CONSTRAINT ck_reminder_schedules_status CHECK (status IN ('SCHEDULED', 'PROCESSING', 'DONE', 'CANCELLED', 'FAILED')),
    CONSTRAINT ck_reminder_schedules_error CHECK (last_error IS NULL OR char_length(last_error) <= 300)
);

CREATE INDEX ix_reminder_schedules_due ON reminder_schedules (due_at) WHERE status IN ('SCHEDULED', 'PROCESSING');

CREATE TRIGGER trg_reminder_schedules_updated_at
    BEFORE UPDATE ON reminder_schedules
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

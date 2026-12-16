-- Phase 16: platform administration, moderation, analytics and audit. V1-V14 are untouched.
--
-- Platform roles are separate from organization roles (memberships.role = OWNER/ADMIN/MEMBER):
-- the old platform value 'ADMIN' becomes 'PLATFORM_ADMIN' so the two can never be confused.

ALTER TABLE users DROP CONSTRAINT ck_users_platform_role;
UPDATE users SET platform_role = 'PLATFORM_ADMIN' WHERE platform_role = 'ADMIN';
ALTER TABLE users ADD CONSTRAINT ck_users_platform_role CHECK (platform_role IN ('USER', 'PLATFORM_MODERATOR', 'PLATFORM_ADMIN'));

-- Suspension by a platform admin (DISABLED stays reserved for account closure).
ALTER TABLE users DROP CONSTRAINT ck_users_status;
ALTER TABLE users ADD CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'DISABLED', 'SUSPENDED'));
ALTER TABLE users ADD COLUMN suspended_at timestamptz;
ALTER TABLE users ADD COLUMN suspended_by uuid REFERENCES users (id) ON DELETE SET NULL;
ALTER TABLE users ADD COLUMN suspension_reason text;
ALTER TABLE users ADD CONSTRAINT ck_users_suspension_reason CHECK (suspension_reason IS NULL OR char_length(suspension_reason) <= 500);

ALTER TABLE organizations ADD COLUMN suspended_at timestamptz;
ALTER TABLE organizations ADD COLUMN suspension_reason text;
ALTER TABLE organizations ADD CONSTRAINT ck_organizations_suspension_reason CHECK (suspension_reason IS NULL OR char_length(suspension_reason) <= 500);

-- ---------------------------------------------------------------- audit log
-- Append-only: rows can be inserted and read, never changed or deleted (enforced by trigger).
-- details holds a small allow-listed JSON object: never passwords, tokens, e-mail bodies,
-- message contents or assignment pairs.
CREATE TABLE audit_log
(
    id              uuid        NOT NULL,
    occurred_at     timestamptz NOT NULL DEFAULT now(),
    scope           text        NOT NULL,
    action          text        NOT NULL,
    actor_user_id   uuid,
    target_type     text,
    target_id       uuid,
    organization_id uuid,
    event_id        uuid,
    details         jsonb       NOT NULL DEFAULT '{}'::jsonb,

    CONSTRAINT pk_audit_log PRIMARY KEY (id),
    CONSTRAINT ck_audit_log_scope CHECK (scope IN ('PLATFORM', 'ORGANIZATION', 'SYSTEM')),
    CONSTRAINT ck_audit_log_action CHECK (action ~ '^[A-Z_]{3,64}$'),
    CONSTRAINT ck_audit_log_details CHECK (jsonb_typeof(details) = 'object' AND octet_length(details::text) <= 4000)
);

CREATE INDEX ix_audit_log_time ON audit_log (occurred_at DESC);
CREATE INDEX ix_audit_log_actor ON audit_log (actor_user_id, occurred_at DESC);
CREATE INDEX ix_audit_log_target ON audit_log (target_type, target_id, occurred_at DESC);
CREATE INDEX ix_audit_log_organization ON audit_log (organization_id, occurred_at DESC);

CREATE FUNCTION audit_log_append_only() RETURNS trigger AS
$$
BEGIN
    RAISE EXCEPTION 'audit_log is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_log_append_only
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_append_only();

-- ---------------------------------------------------------------- user reports
CREATE TABLE user_reports
(
    id               uuid        NOT NULL,
    reported_user_id uuid        NOT NULL,
    reporter_user_id uuid        NOT NULL,
    organization_id  uuid        NOT NULL,
    reason           text        NOT NULL,
    details          text,
    created_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_reports PRIMARY KEY (id),
    CONSTRAINT fk_user_reports_reported FOREIGN KEY (reported_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_reports_reporter FOREIGN KEY (reporter_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_reports_organization FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_reports_distinct CHECK (reported_user_id <> reporter_user_id),
    CONSTRAINT ck_user_reports_reason CHECK (reason IN ('HARASSMENT', 'INAPPROPRIATE', 'SPAM', 'IMPERSONATION', 'OTHER')),
    CONSTRAINT ck_user_reports_details CHECK (details IS NULL OR char_length(details) <= 500)
);

CREATE INDEX ix_user_reports_reported ON user_reports (reported_user_id);
CREATE INDEX ix_user_reports_reporter_time ON user_reports (reporter_user_id, created_at DESC);

-- ---------------------------------------------------------------- platform moderation
-- Platform review state for any report (chat message, wall post/comment, user). No row = OPEN.
-- Organizer handling of wall reports (wall_reports.status) is separate and unchanged.
CREATE TABLE moderation_reviews
(
    source      text        NOT NULL,
    report_id   uuid        NOT NULL,
    status      text        NOT NULL DEFAULT 'OPEN',
    resolution  text,
    assigned_to uuid,
    updated_by  uuid,
    updated_at  timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_moderation_reviews PRIMARY KEY (source, report_id),
    CONSTRAINT fk_moderation_reviews_assignee FOREIGN KEY (assigned_to) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_moderation_reviews_updater FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_moderation_reviews_source CHECK (source IN ('CHAT_MESSAGE', 'WALL_POST', 'WALL_COMMENT', 'USER')),
    CONSTRAINT ck_moderation_reviews_status CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    CONSTRAINT ck_moderation_reviews_resolution CHECK (resolution IS NULL OR resolution IN ('NO_ACTION', 'CONTENT_HIDDEN', 'USER_WARNED', 'USER_SUSPENDED'))
);

CREATE TABLE moderation_notes
(
    id         uuid        NOT NULL,
    source     text        NOT NULL,
    report_id  uuid        NOT NULL,
    author_id  uuid,
    body       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_moderation_notes PRIMARY KEY (id),
    CONSTRAINT fk_moderation_notes_author FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_moderation_notes_source CHECK (source IN ('CHAT_MESSAGE', 'WALL_POST', 'WALL_COMMENT', 'USER')),
    CONSTRAINT ck_moderation_notes_body CHECK (char_length(btrim(body)) BETWEEN 1 AND 2000)
);

CREATE INDEX ix_moderation_notes_report ON moderation_notes (source, report_id, created_at);

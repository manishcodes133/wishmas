-- V2: Accounts and authentication (Phase 03).
-- users, user_avatars, auth_tokens (email verification + password reset), refresh_tokens.
-- All tokens are stored as SHA-256 hex digests; raw tokens exist only in e-mails / cookies.

CREATE TABLE users
(
    id                  uuid        NOT NULL,
    email               text        NOT NULL,
    password_hash       text        NOT NULL,
    full_name           text        NOT NULL,
    display_name        text,
    platform_role       text        NOT NULL DEFAULT 'USER',
    status              text        NOT NULL DEFAULT 'ACTIVE',
    email_verified_at   timestamptz,
    terms_accepted_at   timestamptz NOT NULL,
    terms_version       text        NOT NULL,
    time_zone           text        NOT NULL DEFAULT 'UTC',
    email_notifications boolean     NOT NULL DEFAULT true,
    reminder_emails     boolean     NOT NULL DEFAULT true,
    created_at          timestamptz NOT NULL,
    updated_at          timestamptz NOT NULL,
    version             bigint      NOT NULL DEFAULT 0,
    CONSTRAINT pk_users PRIMARY KEY (id),
    -- Emails are normalised (trim + lower-case) by the application; the CHECK makes the unique
    -- constraint equivalent to a unique index on lower(email).
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email)),
    CONSTRAINT ck_users_platform_role CHECK (platform_role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- One avatar per user, already re-encoded (256x256 PNG) by the application.
-- Stored in the database for now; move to object storage when one is introduced.
CREATE TABLE user_avatars
(
    user_id      uuid        NOT NULL,
    content_type text        NOT NULL,
    data         bytea       NOT NULL,
    created_at   timestamptz NOT NULL,
    updated_at   timestamptz NOT NULL,
    CONSTRAINT pk_user_avatars PRIMARY KEY (user_id),
    CONSTRAINT fk_user_avatars_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TRIGGER trg_user_avatars_updated_at
    BEFORE UPDATE ON user_avatars
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Single-use, time-limited tokens sent by e-mail.
CREATE TABLE auth_tokens
(
    id          uuid        NOT NULL,
    user_id     uuid        NOT NULL,
    type        text        NOT NULL,
    token_hash  text        NOT NULL,
    expires_at  timestamptz NOT NULL,
    consumed_at timestamptz,
    created_at  timestamptz NOT NULL,
    updated_at  timestamptz NOT NULL,
    version     bigint      NOT NULL DEFAULT 0,
    CONSTRAINT pk_auth_tokens PRIMARY KEY (id),
    CONSTRAINT uq_auth_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_tokens_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_auth_tokens_type CHECK (type IN ('VERIFY_EMAIL', 'RESET_PASSWORD'))
);

CREATE INDEX ix_auth_tokens_user_type ON auth_tokens (user_id, type) WHERE consumed_at IS NULL;
CREATE INDEX ix_auth_tokens_expires_at ON auth_tokens (expires_at);

CREATE TRIGGER trg_auth_tokens_updated_at
    BEFORE UPDATE ON auth_tokens
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Rotating refresh tokens. Every login starts a family; each refresh marks the presented token as
-- rotated and issues a successor in the same family. Presenting a rotated token again (outside the
-- short grace period) revokes the whole family.
CREATE TABLE refresh_tokens
(
    id                uuid        NOT NULL,
    user_id           uuid        NOT NULL,
    family_id         uuid        NOT NULL,
    token_hash        text        NOT NULL,
    expires_at        timestamptz NOT NULL,
    family_expires_at timestamptz NOT NULL,
    rotated_at        timestamptz,
    revoked_at        timestamptz,
    created_at        timestamptz NOT NULL,
    updated_at        timestamptz NOT NULL,
    version           bigint      NOT NULL DEFAULT 0,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX ix_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX ix_refresh_tokens_expires_at ON refresh_tokens (expires_at);

CREATE TRIGGER trg_refresh_tokens_updated_at
    BEFORE UPDATE ON refresh_tokens
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

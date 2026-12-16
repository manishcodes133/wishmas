-- V3: Extended profiles, organizations and memberships (Phase 04).
-- V1 and V2 are untouched.

-- ---------------------------------------------------------------------------------------------
-- user_profiles: personal details that are not account/authentication data.
-- Display name, time zone and the picture stay on users / user_avatars (single source of truth).
-- A row is created on first edit; existing accounts are backfilled below.
-- ---------------------------------------------------------------------------------------------
CREATE TABLE user_profiles
(
    user_id            uuid        NOT NULL,
    first_name         text,
    last_name          text,
    username           text,
    phone_number       text,
    bio                text,
    preferred_language text        NOT NULL DEFAULT 'en',
    created_at         timestamptz NOT NULL,
    updated_at         timestamptz NOT NULL,
    CONSTRAINT pk_user_profiles PRIMARY KEY (user_id),
    CONSTRAINT fk_user_profiles_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    -- Usernames are stored lower-case, so a plain unique constraint is case-insensitive.
    CONSTRAINT uq_user_profiles_username UNIQUE (username),
    CONSTRAINT ck_user_profiles_username_format CHECK (username ~ '^[a-z0-9][a-z0-9_.-]{2,29}$'),
    CONSTRAINT ck_user_profiles_language_format CHECK (preferred_language ~ '^[a-z]{2,3}(-[A-Za-z0-9]{2,8})?$')
);

CREATE TRIGGER trg_user_profiles_updated_at
    BEFORE UPDATE ON user_profiles
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

INSERT INTO user_profiles (user_id, first_name, last_name, preferred_language, created_at, updated_at)
SELECT id,
       split_part(btrim(full_name), ' ', 1),
       NULLIF(btrim(substr(btrim(full_name), length(split_part(btrim(full_name), ' ', 1)) + 1)), ''),
       'en',
       now(),
       now()
FROM users;

-- ---------------------------------------------------------------------------------------------
-- organizations
-- There is deliberately NO owner_id column: ownership is the single OWNER membership (see
-- memberships). Storing it twice would let the two copies disagree.
-- ---------------------------------------------------------------------------------------------
CREATE TABLE organizations
(
    id            uuid        NOT NULL,
    name          text        NOT NULL,
    slug          text        NOT NULL,
    description   text,
    type          text        NOT NULL,
    logo_url      text,
    contact_email text,
    website_url   text,
    visibility    text        NOT NULL DEFAULT 'PRIVATE',
    status        text        NOT NULL DEFAULT 'ACTIVE',
    created_at    timestamptz NOT NULL,
    updated_at    timestamptz NOT NULL,
    version       bigint      NOT NULL DEFAULT 0,
    CONSTRAINT pk_organizations PRIMARY KEY (id),
    CONSTRAINT uq_organizations_slug UNIQUE (slug),
    CONSTRAINT ck_organizations_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$' AND char_length(slug) BETWEEN 3 AND 64),
    CONSTRAINT ck_organizations_name_length CHECK (char_length(btrim(name)) BETWEEN 2 AND 100),
    CONSTRAINT ck_organizations_type CHECK (type IN ('COMPANY', 'PRIVATE_GROUP', 'COMMUNITY')),
    CONSTRAINT ck_organizations_visibility CHECK (visibility IN ('PRIVATE', 'PUBLIC')),
    CONSTRAINT ck_organizations_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ARCHIVED'))
);

CREATE TRIGGER trg_organizations_updated_at
    BEFORE UPDATE ON organizations
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------
-- memberships: a user's role in an organization. A user may hold many; never one org id on users.
-- ---------------------------------------------------------------------------------------------
CREATE TABLE memberships
(
    id              uuid        NOT NULL,
    organization_id uuid        NOT NULL,
    user_id         uuid        NOT NULL,
    role            text        NOT NULL,
    status          text        NOT NULL DEFAULT 'ACTIVE',
    joined_at       timestamptz NOT NULL,
    left_at         timestamptz,
    created_at      timestamptz NOT NULL,
    updated_at      timestamptz NOT NULL,
    version         bigint      NOT NULL DEFAULT 0,
    CONSTRAINT pk_memberships PRIMARY KEY (id),
    -- RESTRICT: organizations and accounts are archived/disabled, never hard-deleted by the app.
    CONSTRAINT fk_memberships_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_memberships_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_memberships_org_user UNIQUE (organization_id, user_id),
    CONSTRAINT ck_memberships_role CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    CONSTRAINT ck_memberships_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'LEFT')),
    CONSTRAINT ck_memberships_left_at CHECK ((status = 'LEFT') = (left_at IS NOT NULL))
);

CREATE INDEX ix_memberships_user_status ON memberships (user_id, status);
CREATE INDEX ix_memberships_org_status ON memberships (organization_id, status);

-- At most one owner per organization, ever.
CREATE UNIQUE INDEX uq_memberships_single_owner ON memberships (organization_id) WHERE role = 'OWNER';

CREATE TRIGGER trg_memberships_updated_at
    BEFORE UPDATE ON memberships
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------
-- "An organization must have a valid owner": checked at COMMIT, so creating an organization and
-- its owner membership in one transaction passes, while an organization without an active owner
-- (or an owner who is demoted, removed or suspended) cannot be committed.
-- ---------------------------------------------------------------------------------------------
CREATE FUNCTION assert_organization_has_owner() RETURNS trigger
    LANGUAGE plpgsql AS
$$
DECLARE
    org uuid;
BEGIN
    IF TG_TABLE_NAME = 'organizations' THEN
        org := NEW.id;
    ELSE
        org := OLD.organization_id;
    END IF;

    -- The organization may legitimately be gone (not possible today, but keep the check honest).
    IF EXISTS (SELECT 1 FROM organizations WHERE id = org)
        AND NOT EXISTS (SELECT 1
                        FROM memberships
                        WHERE organization_id = org AND role = 'OWNER' AND status = 'ACTIVE') THEN
        RAISE EXCEPTION 'organization % must have exactly one active owner', org
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER trg_organizations_require_owner
    AFTER INSERT ON organizations
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION assert_organization_has_owner();

CREATE CONSTRAINT TRIGGER trg_memberships_keep_owner
    AFTER UPDATE OR DELETE ON memberships
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    WHEN (OLD.role = 'OWNER')
EXECUTE FUNCTION assert_organization_has_owner();

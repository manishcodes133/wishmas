-- V4: Organization invitations (Phase 05). V1-V3 are untouched.
--
-- Only a SHA-256 hash of the invitation token is stored; the raw token exists in the e-mailed (or
-- once-shown) link and nowhere else. invited_email is stored normalized (trimmed, lower-case).
CREATE TABLE organization_invitations
(
    id                  uuid        NOT NULL,
    organization_id     uuid        NOT NULL,
    invitation_type     text        NOT NULL,
    invited_email       text        NOT NULL,
    invited_by_user_id  uuid        NOT NULL,
    accepted_by_user_id uuid,
    membership_role     text        NOT NULL DEFAULT 'MEMBER',
    personal_message    text,
    token_hash          text        NOT NULL,
    status              text        NOT NULL DEFAULT 'PENDING',
    delivery_status     text        NOT NULL DEFAULT 'QUEUED',
    send_count          integer     NOT NULL DEFAULT 0,
    last_sent_at        timestamptz,
    expires_at          timestamptz NOT NULL,
    accepted_at         timestamptz,
    declined_at         timestamptz,
    revoked_at          timestamptz,
    created_at          timestamptz NOT NULL,
    updated_at          timestamptz NOT NULL,
    version             bigint      NOT NULL DEFAULT 0,
    CONSTRAINT pk_organization_invitations PRIMARY KEY (id),
    CONSTRAINT fk_org_invitations_organization_id FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_org_invitations_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users (id),
    CONSTRAINT fk_org_invitations_accepted_by FOREIGN KEY (accepted_by_user_id) REFERENCES users (id),
    CONSTRAINT uq_org_invitations_token_hash UNIQUE (token_hash),
    -- An invitation can never grant ownership: there is exactly one owner and it is not transferable by invitation.
    CONSTRAINT ck_org_invitations_role CHECK (membership_role IN ('ADMIN', 'MEMBER')),
    CONSTRAINT ck_org_invitations_type CHECK (invitation_type IN ('ORGANIZATION', 'PRIVATE_GROUP')),
    CONSTRAINT ck_org_invitations_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'REVOKED')),
    CONSTRAINT ck_org_invitations_delivery CHECK (delivery_status IN ('NOT_SENT', 'QUEUED', 'SENT', 'FAILED')),
    CONSTRAINT ck_org_invitations_email CHECK (invited_email = lower(btrim(invited_email)) AND char_length(invited_email) BETWEEN 3 AND 254),
    CONSTRAINT ck_org_invitations_message CHECK (personal_message IS NULL OR char_length(personal_message) <= 500),
    CONSTRAINT ck_org_invitations_accepted CHECK ((status = 'ACCEPTED') = (accepted_at IS NOT NULL AND accepted_by_user_id IS NOT NULL)),
    CONSTRAINT ck_org_invitations_declined CHECK ((status = 'DECLINED') = (declined_at IS NOT NULL)),
    CONSTRAINT ck_org_invitations_revoked CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL))
);

CREATE INDEX ix_org_invitations_org_created ON organization_invitations (organization_id, created_at DESC, id);
CREATE INDEX ix_org_invitations_email ON organization_invitations (invited_email);
CREATE INDEX ix_org_invitations_status ON organization_invitations (status);
CREATE INDEX ix_org_invitations_expires_at ON organization_invitations (expires_at) WHERE status = 'PENDING';
CREATE INDEX ix_org_invitations_invited_by ON organization_invitations (invited_by_user_id);

-- At most one PENDING invitation per organization and address (duplicates are impossible, not just unlikely).
CREATE UNIQUE INDEX uq_org_invitations_one_pending ON organization_invitations (organization_id, invited_email) WHERE status = 'PENDING';

CREATE TRIGGER trg_org_invitations_updated_at
    BEFORE UPDATE ON organization_invitations
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- V9: anonymous Secret Santa chat (Phase 10). V1-V8 are untouched.
--
-- One conversation per active assignment (matching run + Santa). The Santa appears to their recipient
-- only as a persona generated per conversation, so it cannot be followed across events. The real
-- user ids are stored for authorization and never leave the backend.

CREATE TABLE chat_conversations
(
    id                 uuid        NOT NULL,
    event_id           uuid        NOT NULL,
    run_id             uuid        NOT NULL,
    santa_user_id      uuid        NOT NULL,
    recipient_user_id  uuid        NOT NULL,
    santa_persona      text        NOT NULL,
    last_seq           bigint      NOT NULL DEFAULT 0,
    last_message_at    timestamptz,
    blocked_by_user_id uuid,
    blocked_at         timestamptz,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_chat_conversations PRIMARY KEY (id),
    CONSTRAINT fk_chat_conversations_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_chat_conversations_run FOREIGN KEY (run_id) REFERENCES matching_runs (id),
    CONSTRAINT fk_chat_conversations_santa FOREIGN KEY (santa_user_id) REFERENCES users (id),
    CONSTRAINT fk_chat_conversations_recipient FOREIGN KEY (recipient_user_id) REFERENCES users (id),
    CONSTRAINT fk_chat_conversations_blocker FOREIGN KEY (blocked_by_user_id) REFERENCES users (id),
    CONSTRAINT uq_chat_conversations_santa UNIQUE (run_id, santa_user_id),
    CONSTRAINT uq_chat_conversations_recipient UNIQUE (run_id, recipient_user_id),
    CONSTRAINT ck_chat_conversations_distinct CHECK (santa_user_id <> recipient_user_id),
    CONSTRAINT ck_chat_conversations_persona CHECK (char_length(santa_persona) BETWEEN 1 AND 60),
    CONSTRAINT ck_chat_conversations_seq CHECK (last_seq >= 0),
    CONSTRAINT ck_chat_conversations_blocked CHECK ((blocked_by_user_id IS NULL) = (blocked_at IS NULL))
);

CREATE INDEX ix_chat_conversations_event ON chat_conversations (event_id);

CREATE TRIGGER trg_chat_conversations_updated_at
    BEFORE UPDATE ON chat_conversations
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Who belongs to a conversation, in which role, and how far they have read.
CREATE TABLE chat_conversation_members
(
    conversation_id uuid        NOT NULL,
    user_id         uuid        NOT NULL,
    role            text        NOT NULL,
    last_read_seq   bigint      NOT NULL DEFAULT 0,
    last_read_at    timestamptz,

    CONSTRAINT pk_chat_conversation_members PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT fk_chat_members_conversation FOREIGN KEY (conversation_id) REFERENCES chat_conversations (id),
    CONSTRAINT fk_chat_members_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_chat_members_role UNIQUE (conversation_id, role),
    CONSTRAINT ck_chat_members_role CHECK (role IN ('SANTA', 'RECIPIENT')),
    CONSTRAINT ck_chat_members_read CHECK (last_read_seq >= 0)
);

CREATE INDEX ix_chat_members_user ON chat_conversation_members (user_id);

CREATE TABLE chat_messages
(
    id                uuid        NOT NULL,
    conversation_id   uuid        NOT NULL,
    seq               bigint      NOT NULL,
    sender_user_id    uuid        NOT NULL,
    sender_role       text        NOT NULL,
    client_message_id uuid        NOT NULL,
    body              text        NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_chat_messages PRIMARY KEY (id),
    CONSTRAINT fk_chat_messages_conversation FOREIGN KEY (conversation_id) REFERENCES chat_conversations (id),
    CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_user_id) REFERENCES users (id),
    CONSTRAINT uq_chat_messages_seq UNIQUE (conversation_id, seq),
    -- Duplicate submissions (retries, reconnects) map to the message already stored.
    CONSTRAINT uq_chat_messages_client_id UNIQUE (conversation_id, sender_user_id, client_message_id),
    CONSTRAINT ck_chat_messages_role CHECK (sender_role IN ('SANTA', 'RECIPIENT')),
    CONSTRAINT ck_chat_messages_body CHECK (char_length(body) BETWEEN 1 AND 1000),
    CONSTRAINT ck_chat_messages_seq CHECK (seq > 0)
);

CREATE TABLE chat_message_reports
(
    id               uuid        NOT NULL,
    message_id       uuid        NOT NULL,
    conversation_id  uuid        NOT NULL,
    event_id         uuid        NOT NULL,
    reporter_user_id uuid        NOT NULL,
    reason           text        NOT NULL,
    details          text,
    status           text        NOT NULL DEFAULT 'OPEN',
    created_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_chat_message_reports PRIMARY KEY (id),
    CONSTRAINT fk_chat_reports_message FOREIGN KEY (message_id) REFERENCES chat_messages (id),
    CONSTRAINT fk_chat_reports_conversation FOREIGN KEY (conversation_id) REFERENCES chat_conversations (id),
    CONSTRAINT fk_chat_reports_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_chat_reports_reporter FOREIGN KEY (reporter_user_id) REFERENCES users (id),
    CONSTRAINT uq_chat_reports_message_reporter UNIQUE (message_id, reporter_user_id),
    CONSTRAINT ck_chat_reports_reason CHECK (reason IN ('HARASSMENT', 'INAPPROPRIATE', 'SPAM', 'IDENTITY', 'OTHER')),
    CONSTRAINT ck_chat_reports_details CHECK (details IS NULL OR char_length(details) <= 500),
    CONSTRAINT ck_chat_reports_status CHECK (status IN ('OPEN', 'REVIEWED', 'DISMISSED'))
);

CREATE INDEX ix_chat_reports_status ON chat_message_reports (status, created_at);

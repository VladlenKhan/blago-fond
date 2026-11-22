CREATE TABLE user_accounts (
    id UUID PRIMARY KEY,
    email VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(60) NOT NULL,
    active BOOLEAN NOT NULL,
    must_change_password BOOLEAN NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL CHECK (role IN ('VIEWER', 'EDITOR', 'ADMIN')),
    PRIMARY KEY (user_id, role)
);
CREATE TABLE refresh_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX refresh_sessions_user ON refresh_sessions(user_id);
CREATE INDEX refresh_sessions_expiry ON refresh_sessions(expires_at);

CREATE TABLE donation_notes (
    id UUID PRIMARY KEY,
    donation_uuid UUID NOT NULL REFERENCES donations(uuid) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES user_accounts(id),
    body VARCHAR(2000) NOT NULL,
    pinned BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX donation_notes_history ON donation_notes(donation_uuid, pinned DESC, created_at DESC);

CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES user_accounts(id),
    actor VARCHAR(100) NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id UUID,
    occurred_at TIMESTAMPTZ NOT NULL,
    details VARCHAR(250) NOT NULL,
    correlation_id UUID NOT NULL
);
CREATE INDEX audit_time ON audit_events(occurred_at);
CREATE INDEX audit_event_type ON audit_events(event_type);

CREATE TABLE csv_previews (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    mode VARCHAR(20) NOT NULL,
    contents TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX csv_previews_expiry ON csv_previews(expires_at);

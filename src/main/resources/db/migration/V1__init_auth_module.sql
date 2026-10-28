-- Module 1: Auth & Accounts (4NF)
CREATE TABLE users (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name           VARCHAR(120) NOT NULL,
    phone               VARCHAR(20),
    email               VARCHAR(255),
    password_hash       VARCHAR(255) NOT NULL,
    account_status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    phone_verified_at   TIMESTAMPTZ,
    password_reset_at   TIMESTAMPTZ,
    password_reset_note VARCHAR(500),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_users_phone UNIQUE (phone),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_contact_required    CHECK (phone IS NOT NULL OR email IS NOT NULL),
    CONSTRAINT ck_users_phone_not_blank     CHECK (phone IS NULL OR btrim(phone) <> ''),
    CONSTRAINT ck_users_email_not_blank     CHECK (email IS NULL OR btrim(email) <> ''),
    CONSTRAINT ck_users_full_name_not_blank CHECK (btrim(full_name) <> ''),
    CONSTRAINT ck_users_account_status
        CHECK (account_status IN ('ACTIVE', 'PENDING', 'SUSPENDED', 'CLOSED'))
);

CREATE TABLE auth_sessions (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash VARCHAR(128) NOT NULL,
    device_info        VARCHAR(255),
    expires_at         TIMESTAMPTZ  NOT NULL,
    revoked_at         TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_auth_sessions_refresh_token_hash UNIQUE (refresh_token_hash)
);

CREATE INDEX ix_auth_sessions_user_expires ON auth_sessions (user_id, expires_at);
CREATE INDEX ix_auth_sessions_expires      ON auth_sessions (expires_at);

CREATE TABLE blacklist_tokens (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    token_hash VARCHAR(128) NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_blacklist_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX ix_blacklist_tokens_expires_at ON blacklist_tokens (expires_at);

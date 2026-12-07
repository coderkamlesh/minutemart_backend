-- Identity module schema and tables

CREATE SCHEMA IF NOT EXISTS identity;

CREATE TABLE identity.account
(
    id                        UUID                     NOT NULL,
    email                     VARCHAR(254),
    phone_number              VARCHAR(16),
    password_hash             VARCHAR(255),
    status                    VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    email_verified            BOOLEAN                  NOT NULL DEFAULT FALSE,
    phone_verified            BOOLEAN                  NOT NULL DEFAULT FALSE,
    last_login_at             TIMESTAMP WITH TIME ZONE,
    registration_completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_identity_account PRIMARY KEY (id),
    CONSTRAINT uq_identity_account_email UNIQUE (email),
    CONSTRAINT uq_identity_account_phone_number UNIQUE (phone_number),
    CONSTRAINT chk_identity_account_contact CHECK (email IS NOT NULL OR phone_number IS NOT NULL),
    CONSTRAINT chk_identity_account_status CHECK (status IN ('ACTIVE', 'BLOCKED', 'DELETED'))
);

CREATE TABLE identity.account_role
(
    id         UUID        NOT NULL,
    account_id UUID        NOT NULL,
    role       VARCHAR(64) NOT NULL,
    CONSTRAINT pk_identity_account_role PRIMARY KEY (id),
    CONSTRAINT fk_identity_account_role_account FOREIGN KEY (account_id)
        REFERENCES identity.account (id) ON DELETE CASCADE,
    CONSTRAINT uq_account_role_account_role UNIQUE (account_id, role),
    CONSTRAINT chk_identity_account_role_name CHECK (
        role IN (
            'CUSTOMER',
            'SELLER',
            'ADMIN',
            'WAREHOUSE_MANAGER',
            'WAREHOUSE_STAFF',
            'STORE_MANAGER',
            'STORE_STAFF',
            'DELIVERY_PARTNER'
        )
    )
);

CREATE TABLE identity.otp_challenge
(
    id          UUID                     NOT NULL,
    destination VARCHAR(254)             NOT NULL,
    code_hash   VARCHAR(255)             NOT NULL,
    purpose     VARCHAR(64)              NOT NULL,
    attempts    INTEGER                  NOT NULL DEFAULT 0,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_identity_otp_challenge PRIMARY KEY (id),
    CONSTRAINT chk_identity_otp_challenge_attempts CHECK (attempts >= 0)
);

CREATE INDEX idx_otp_challenge_dest_purpose_created
    ON identity.otp_challenge (destination, purpose, created_at DESC);

CREATE TABLE identity.session
(
    id                 UUID                     NOT NULL,
    account_id         UUID                     NOT NULL,
    refresh_token_hash VARCHAR(255)             NOT NULL,
    device_id          VARCHAR(255),
    ip_address         VARCHAR(45),
    expires_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at         TIMESTAMP WITH TIME ZONE,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    revocation_reason  VARCHAR(64),
    CONSTRAINT pk_identity_session PRIMARY KEY (id),
    CONSTRAINT fk_identity_session_account FOREIGN KEY (account_id)
        REFERENCES identity.account (id) ON DELETE CASCADE,
    CONSTRAINT uq_identity_session_refresh_token_hash UNIQUE (refresh_token_hash)
);

CREATE INDEX idx_session_active_account
    ON identity.session (account_id)
    WHERE revoked_at IS NULL;

CREATE INDEX idx_session_expires_at
    ON identity.session (expires_at);

CREATE TABLE identity.refresh_token
(
    id                   UUID                     NOT NULL,
    session_id           UUID                     NOT NULL,
    token_hash           VARCHAR(255)             NOT NULL,
    issued_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at          TIMESTAMP WITH TIME ZONE,
    replaced_by_token_id UUID,
    CONSTRAINT pk_identity_refresh_token PRIMARY KEY (id),
    CONSTRAINT fk_identity_refresh_token_session FOREIGN KEY (session_id)
        REFERENCES identity.session (id) ON DELETE CASCADE,
    CONSTRAINT fk_identity_refresh_token_replaced_by FOREIGN KEY (replaced_by_token_id)
        REFERENCES identity.refresh_token (id) ON DELETE SET NULL,
    CONSTRAINT uq_identity_refresh_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_token_session_id
    ON identity.refresh_token (session_id);

CREATE TABLE identity.registration_token
(
    id          UUID                     NOT NULL,
    account_id  UUID                     NOT NULL,
    token_hash  VARCHAR(255)             NOT NULL,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_identity_registration_token PRIMARY KEY (id),
    CONSTRAINT fk_identity_registration_token_account FOREIGN KEY (account_id)
        REFERENCES identity.account (id) ON DELETE CASCADE,
    CONSTRAINT uq_identity_registration_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_registration_token_account_id
    ON identity.registration_token (account_id);

CREATE INDEX idx_registration_token_expires_at
    ON identity.registration_token (expires_at);

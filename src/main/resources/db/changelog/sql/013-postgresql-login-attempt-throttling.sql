CREATE TABLE login_attempts (
    dimension VARCHAR(16) NOT NULL,
    key_hash CHAR(64) NOT NULL,
    failure_count INTEGER NOT NULL,
    window_started_at TIMESTAMPTZ NOT NULL,
    locked_until TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_login_attempts PRIMARY KEY (dimension, key_hash),
    CONSTRAINT ck_login_attempts_dimension CHECK (dimension IN ('ACCOUNT', 'CLIENT')),
    CONSTRAINT ck_login_attempts_failure_count CHECK (failure_count > 0)
);

CREATE INDEX idx_login_attempts_expires_at
    ON login_attempts (expires_at);

CREATE INDEX idx_login_attempts_locked_until
    ON login_attempts (locked_until)
    WHERE locked_until IS NOT NULL;

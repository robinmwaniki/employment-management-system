CREATE TABLE login_attempts (
    bucket_type VARCHAR(16) NOT NULL
        CHECK (bucket_type IN ('account', 'client')),
    bucket_hash CHAR(64) NOT NULL,
    failure_count INTEGER NOT NULL CHECK (failure_count >= 1),
    window_started_at TIMESTAMPTZ NOT NULL,
    locked_until TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_login_attempts PRIMARY KEY (bucket_type, bucket_hash)
);

CREATE INDEX idx_login_attempts_expiry ON login_attempts (expires_at);
CREATE INDEX idx_login_attempts_active_locks
    ON login_attempts (locked_until)
    WHERE locked_until IS NOT NULL;

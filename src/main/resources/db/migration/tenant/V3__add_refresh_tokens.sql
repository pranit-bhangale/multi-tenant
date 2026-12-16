-- Tenant-scoped refresh token store supporting single-use rotation & reuse detection

CREATE TABLE IF NOT EXISTS refresh_tokens
(
    id              UUID         NOT NULL,
    jti             VARCHAR(128) NOT NULL,
    user_id         UUID         NOT NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    revoked         BOOLEAN      NOT NULL DEFAULT FALSE,
    replaced_by_jti VARCHAR(128),

    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    created_by      UUID,
    updated_by      UUID,

    CONSTRAINT pk_tenant_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_tenant_refresh_tokens_jti UNIQUE (jti),
    CONSTRAINT fk_tenant_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tenant_refresh_tokens_user_active
    ON refresh_tokens (user_id, expires_at)
    WHERE revoked = FALSE;

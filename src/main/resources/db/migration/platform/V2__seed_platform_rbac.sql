-- Platform-level RBAC and refresh-token tables for PLATFORM_ADMIN authentication (no companyCode required)

CREATE TABLE IF NOT EXISTS platform.users
(
    id         UUID         NOT NULL,
    username   VARCHAR(100) NOT NULL,
    password   VARCHAR(255) NOT NULL,
    email      VARCHAR(255) NOT NULL,
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,

    version    BIGINT       NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    created_by UUID,
    updated_by UUID,

    CONSTRAINT pk_platform_users PRIMARY KEY (id),
    CONSTRAINT uk_platform_users_username UNIQUE (username),
    CONSTRAINT uk_platform_users_email UNIQUE (email)
);

CREATE TABLE IF NOT EXISTS platform.roles
(
    id          UUID         NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255) NOT NULL,

    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    created_by  UUID,
    updated_by  UUID,

    CONSTRAINT pk_platform_roles PRIMARY KEY (id),
    CONSTRAINT uk_platform_roles_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS platform.permissions
(
    id          UUID         NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,

    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    created_by  UUID,
    updated_by  UUID,

    CONSTRAINT pk_platform_permissions PRIMARY KEY (id),
    CONSTRAINT uk_platform_permissions_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS platform.user_roles
(
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,

    CONSTRAINT pk_platform_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_platform_user_roles_user FOREIGN KEY (user_id) REFERENCES platform.users (id) ON DELETE CASCADE,
    CONSTRAINT fk_platform_user_roles_role FOREIGN KEY (role_id) REFERENCES platform.roles (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS platform.role_permissions
(
    role_id       UUID NOT NULL,
    permission_id UUID NOT NULL,

    CONSTRAINT pk_platform_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_platform_role_permissions_role FOREIGN KEY (role_id) REFERENCES platform.roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_platform_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES platform.permissions (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS platform.refresh_tokens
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

    CONSTRAINT pk_platform_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_platform_refresh_tokens_jti UNIQUE (jti),
    CONSTRAINT fk_platform_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES platform.users (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_platform_refresh_tokens_user_active
    ON platform.refresh_tokens (user_id, expires_at)
    WHERE revoked = FALSE;

-- Seed PLATFORM_ADMIN role & platform permissions inside platform schema
INSERT INTO platform.permissions (id, name, description, version, created_at, updated_at)
VALUES
    ('00000000-0000-0000-0000-000000000001', 'TENANT_READ',    'Inspect platform tenant registry',                    0, NOW(), NOW()),
    ('00000000-0000-0000-0000-000000000002', 'TENANT_APPROVE', 'Approve pending tenants and provision tenant schemas', 0, NOW(), NOW()),
    ('00000000-0000-0000-0000-000000000003', 'TENANT_MANAGE',  'Activate, deactivate, or suspend tenants',             0, NOW(), NOW())
ON CONFLICT (name) DO NOTHING;

INSERT INTO platform.roles (id, name, description, version, created_at, updated_at)
VALUES
    ('00000000-0000-0000-0000-000000000101', 'PLATFORM_ADMIN', 'Platform administrator governing tenant onboarding and lifecycle', 0, NOW(), NOW())
ON CONFLICT (name) DO NOTHING;

INSERT INTO platform.role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM platform.roles r
CROSS JOIN platform.permissions p
WHERE r.name = 'PLATFORM_ADMIN'
ON CONFLICT DO NOTHING;

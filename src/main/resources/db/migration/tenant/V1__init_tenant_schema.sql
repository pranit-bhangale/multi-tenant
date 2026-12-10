-- Tenant-scoped RBAC & identity tables (deployed inside each tenant_<company_code> schema)

CREATE TABLE IF NOT EXISTS users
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

    CONSTRAINT pk_tenant_users PRIMARY KEY (id),
    CONSTRAINT uk_tenant_users_username UNIQUE (username),
    CONSTRAINT uk_tenant_users_email UNIQUE (email)
);

CREATE INDEX IF NOT EXISTS idx_tenant_users_active
    ON users (deleted, enabled);

CREATE TABLE IF NOT EXISTS roles
(
    id          UUID         NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255) NOT NULL,

    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    created_by  UUID,
    updated_by  UUID,

    CONSTRAINT pk_tenant_roles PRIMARY KEY (id),
    CONSTRAINT uk_tenant_roles_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS permissions
(
    id          UUID         NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,

    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    created_by  UUID,
    updated_by  UUID,

    CONSTRAINT pk_tenant_permissions PRIMARY KEY (id),
    CONSTRAINT uk_tenant_permissions_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS user_roles
(
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,

    CONSTRAINT pk_tenant_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_tenant_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_tenant_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tenant_user_roles_role_id
    ON user_roles (role_id);

CREATE TABLE IF NOT EXISTS role_permissions
(
    role_id       UUID NOT NULL,
    permission_id UUID NOT NULL,

    CONSTRAINT pk_tenant_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_tenant_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_tenant_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tenant_role_permissions_permission_id
    ON role_permissions (permission_id);

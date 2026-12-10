CREATE SCHEMA IF NOT EXISTS platform;

CREATE TABLE IF NOT EXISTS platform.tenants
(
    tenant_id      UUID         NOT NULL,
    company_name   VARCHAR(255) NOT NULL,
    company_code   VARCHAR(50)  NOT NULL,
    schema_name    VARCHAR(64)  NOT NULL,
    email          VARCHAR(255) NOT NULL,
    status         VARCHAR(32)  NOT NULL DEFAULT 'PENDING',
    deleted        BOOLEAN      NOT NULL DEFAULT FALSE,

    admin_username VARCHAR(100) NOT NULL,
    admin_email    VARCHAR(255) NOT NULL,
    admin_password VARCHAR(255) NOT NULL,

    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    created_by     UUID,
    updated_by     UUID,

    CONSTRAINT pk_platform_tenants PRIMARY KEY (tenant_id),
    CONSTRAINT uk_platform_tenants_company_code UNIQUE (company_code),
    CONSTRAINT uk_platform_tenants_schema_name UNIQUE (schema_name),
    CONSTRAINT uk_platform_tenants_email UNIQUE (email),
    CONSTRAINT chk_platform_tenants_status CHECK (
        status IN ('PENDING', 'PROVISIONING', 'APPROVED', 'ACTIVE', 'SUSPENDED', 'INACTIVE')
    )
);

CREATE INDEX IF NOT EXISTS idx_platform_tenants_status
    ON platform.tenants (status)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_platform_tenants_company_code
    ON platform.tenants (company_code);

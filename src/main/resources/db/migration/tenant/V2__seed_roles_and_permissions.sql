-- Seed constant roles & permissions in each provisioned tenant schema.
-- Permissions are assigned ONLY to roles, and users are assigned roles.

INSERT INTO permissions (id, name, description, version, created_at, updated_at)
VALUES
    ('10000000-0000-0000-0000-000000000001', 'USER_READ',        'Read user profiles and directory entries',   0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000002', 'USER_CREATE',      'Create new users inside the tenant',       0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000003', 'USER_UPDATE',      'Update user details and role assignments',   0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000004', 'USER_DELETE',      'Soft-delete users inside the tenant',        0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000005', 'USER_HARD_DELETE', 'Permanently delete users from tenant DB',  0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000006', 'ROLE_READ',        'Read tenant roles and permission matrix',    0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000007', 'ROLE_MANAGE',      'Assign permissions to tenant roles',         0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000008', 'REPORT_VIEW',      'Execute analytical RBAC and tenant reports', 0, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000009', 'REPORT_EXPORT',    'Export analytical reports',                  0, NOW(), NOW())
ON CONFLICT (name) DO NOTHING;

INSERT INTO roles (id, name, description, version, created_at, updated_at)
VALUES
    ('20000000-0000-0000-0000-000000000001', 'TENANT_ADMIN', 'Full administrative control within the tenant schema', 0, NOW(), NOW()),
    ('20000000-0000-0000-0000-000000000002', 'MANAGER',      'Manage users and view analytical reports',             0, NOW(), NOW()),
    ('20000000-0000-0000-0000-000000000003', 'ANALYST',      'Read directory and execute jOOQ analytical reports',   0, NOW(), NOW()),
    ('20000000-0000-0000-0000-000000000004', 'USER',         'Standard tenant user with read-only access',           0, NOW(), NOW())
ON CONFLICT (name) DO NOTHING;

-- TENANT_ADMIN -> all permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.name = 'TENANT_ADMIN'
ON CONFLICT DO NOTHING;

-- MANAGER -> USER_READ, USER_CREATE, USER_UPDATE, USER_DELETE, ROLE_READ, REPORT_VIEW
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name IN ('USER_READ', 'USER_CREATE', 'USER_UPDATE', 'USER_DELETE', 'ROLE_READ', 'REPORT_VIEW')
WHERE r.name = 'MANAGER'
ON CONFLICT DO NOTHING;

-- ANALYST -> USER_READ, ROLE_READ, REPORT_VIEW, REPORT_EXPORT
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name IN ('USER_READ', 'ROLE_READ', 'REPORT_VIEW', 'REPORT_EXPORT')
WHERE r.name = 'ANALYST'
ON CONFLICT DO NOTHING;

-- USER -> USER_READ
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name IN ('USER_READ')
WHERE r.name = 'USER'
ON CONFLICT DO NOTHING;

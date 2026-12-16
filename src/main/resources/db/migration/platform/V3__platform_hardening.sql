-- Drop NOT NULL on temporary initial admin_password so it can be scrubbed once migrated to tenant_<company_code>.users
ALTER TABLE platform.tenants
    ALTER COLUMN admin_password DROP NOT NULL;

export type TenantStatus =
  | 'PENDING'
  | 'PROVISIONING'
  | 'APPROVED'
  | 'ACTIVE'
  | 'SUSPENDED'
  | 'INACTIVE';

export interface TenantRegisterRequest {
  companyName: string;
  companyCode: string;
  email: string;
  adminUsername: string;
  adminEmail: string;
  adminPassword: string;
}

export interface TenantResponse {
  tenantId: string;
  companyName: string;
  companyCode: string;
  schemaName: string;
  email: string;
  status: TenantStatus;
  adminUsername: string;
  adminEmail: string;
  loginLink: string | null;
  registrationLink: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export type ProvisioningStage =
  | 'PENDING'
  | 'PROVISIONING_STARTED'
  | 'SCHEMA_CREATED'
  | 'MIGRATIONS_APPLIED'
  | 'ROLES_SEEDED'
  | 'ADMIN_MIGRATED'
  | 'APPROVED'
  | 'ACTIVE'
  | 'PROVISIONING_FAILED';

export interface TenantProvisioningEvent {
  tenantId: string;
  schemaName: string;
  stage?: ProvisioningStage;
  message: string;
  reason?: string;
  occurredAt: string;
}

export interface TenantStatusBreakdownRow {
  status: TenantStatus;
  count: number;
}

export interface TenantSummaryRow {
  tenantId: string;
  companyName: string;
  companyCode: string;
  schemaName: string;
  email: string;
  status: TenantStatus;
  deleted: boolean;
  adminUsername: string;
  adminEmail: string;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface TenantReportResponse {
  totalTenants: number;
  activeTenants: number;
  pendingTenants: number;
  provisioningTenants: number;
  approvedTenants: number;
  suspendedTenants: number;
  inactiveTenants: number;
  deletedTenants: number;
  statusBreakdown: TenantStatusBreakdownRow[];
  tenants: TenantSummaryRow[];
  generatedAt: string;
}

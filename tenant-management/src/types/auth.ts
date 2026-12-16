export type RoleName =
  | 'PLATFORM_ADMIN'
  | 'TENANT_ADMIN'
  | 'MANAGER'
  | 'ANALYST'
  | 'USER';

export type PermissionName =
  | 'USER_READ'
  | 'USER_CREATE'
  | 'USER_UPDATE'
  | 'USER_DELETE'
  | 'USER_HARD_DELETE'
  | 'ROLE_READ'
  | 'ROLE_MANAGE'
  | 'REPORT_VIEW'
  | 'REPORT_EXPORT'
  | 'TENANT_READ'
  | 'TENANT_APPROVE'
  | 'TENANT_MANAGE';

export interface GrantedAuthority {
  authority: string;
}

export interface UserDetail {
  userId: string;
  tenantId: string | null;
  schemaName: string;
  username: string;
  email: string | null;
  authorities: GrantedAuthority[];
  deleted: boolean;
  enabled: boolean;
}

export interface AuthTokenResponse {
  expiresInSeconds: number;
  tenantId: string | null;
  schemaName: string;
  username: string;
  roles: RoleName[];
  permissions: PermissionName[];
}

export interface LoginRequest {
  companyCode?: string;
  username: string;
  password: string;
}

export interface RegisterUserRequest {
  companyCode: string;
  username: string;
  email: string;
  password: string;
}

export interface UserSummary {
  id: string;
  username: string;
  email: string;
  enabled: boolean;
  deleted: boolean;
  roles: RoleName[];
}

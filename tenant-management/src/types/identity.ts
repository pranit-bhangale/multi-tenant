import type { PermissionName, RoleName } from './auth';

export interface UserResponse {
  id: string;
  username: string;
  email: string;
  enabled: boolean;
  deleted: boolean;
  roles: RoleName[];
  effectivePermissions: PermissionName[];
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateUserRequest {
  username: string;
  email: string;
  password: string;
  roles: RoleName[];
}

export interface AssignRolesRequest {
  roles: RoleName[];
}

export interface RoleResponse {
  id: string;
  name: RoleName;
  description: string;
  permissions: PermissionName[];
}

export interface PermissionResponse {
  id: string;
  name: PermissionName;
  description: string;
}

export interface AssignPermissionsRequest {
  permissions: PermissionName[];
}

export interface RoleBreakdownRow {
  roleName: string;
  description: string;
  assignedUserCount: number;
  assignedPermissionCount: number;
}

export interface UserAccessRow {
  userId: string;
  username: string;
  email: string;
  enabled: boolean;
  deleted: boolean;
  roles: string[];
  effectivePermissions: string[];
}

export interface TenantRbacReportResponse {
  tenantSchema: string;
  totalUsers: number;
  activeUsers: number;
  disabledUsers: number;
  softDeletedUsers: number;
  roleBreakdown: RoleBreakdownRow[];
  userAccessMatrix: UserAccessRow[];
  generatedAt: string;
}

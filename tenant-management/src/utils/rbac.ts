import type { PermissionName, RoleName, UserDetail } from '@/types/auth';

export const TENANT_ROLE_NAMES: RoleName[] = ['TENANT_ADMIN', 'MANAGER', 'ANALYST', 'USER'];

export function extractRoles(user: UserDetail | null): RoleName[] {
  if (!user?.authorities) return [];
  return user.authorities
    .map((a) => a.authority)
    .filter((auth) => auth.startsWith('ROLE_'))
    .map((auth) => auth.replace(/^ROLE_/, '') as RoleName);
}

export function extractPermissions(user: UserDetail | null): PermissionName[] {
  if (!user?.authorities) return [];
  return user.authorities
    .map((a) => a.authority)
    .filter((auth) => auth.startsWith('PERM_'))
    .map((auth) => auth.replace(/^PERM_/, '') as PermissionName);
}

export function hasRole(user: UserDetail | null, role: RoleName): boolean {
  return extractRoles(user).includes(role);
}

export function hasPermission(user: UserDetail | null, permission: PermissionName): boolean {
  return extractPermissions(user).includes(permission);
}

export function formatRoleLabel(role: string): string {
  return role
    .replace(/^ROLE_/, '')
    .replace(/_/g, ' ')
    .toLowerCase()
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

export function formatPermissionLabel(perm: string): string {
  return perm
    .replace(/^PERM_/, '')
    .replace(/_/g, ' ')
    .toLowerCase()
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

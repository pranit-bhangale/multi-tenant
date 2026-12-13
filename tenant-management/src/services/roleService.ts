import { apiRequest } from '@/lib/api/apiClient';
import type { RoleName } from '@/types/auth';
import type { AssignPermissionsRequest, PermissionResponse, RoleResponse } from '@/types/identity';

export const roleService = {
  listRoles: (): Promise<RoleResponse[]> =>
    apiRequest<RoleResponse[]>('/api/roles', { method: 'GET' }),

  listPermissions: (): Promise<PermissionResponse[]> =>
    apiRequest<PermissionResponse[]>('/api/roles/permissions', { method: 'GET' }),

  assignPermissions: (roleName: RoleName, payload: AssignPermissionsRequest): Promise<RoleResponse> =>
    apiRequest<RoleResponse>(`/api/roles/${roleName}/permissions`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
};

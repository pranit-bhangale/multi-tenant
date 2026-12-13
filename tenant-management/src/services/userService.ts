import { apiRequest } from '@/lib/api/apiClient';
import type { PageResponse } from '@/types/api';
import type { AssignRolesRequest, CreateUserRequest, UserResponse } from '@/types/identity';

export interface ListUsersParams {
  page?: number;
  size?: number;
  includeDeleted?: boolean;
  keyword?: string;
}

export const userService = {
  getUsers: (params: ListUsersParams = {}): Promise<PageResponse<UserResponse>> =>
    apiRequest<PageResponse<UserResponse>>('/api/users', {
      method: 'GET',
      params: {
        page: params.page ?? 0,
        size: params.size ?? 10,
        includeDeleted: params.includeDeleted ?? false,
        keyword: params.keyword,
      },
    }),

  getUserById: (userId: string): Promise<UserResponse> =>
    apiRequest<UserResponse>(`/api/users/${userId}`, { method: 'GET' }),

  createUser: (payload: CreateUserRequest): Promise<UserResponse> =>
    apiRequest<UserResponse>('/api/users', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  assignRoles: (userId: string, payload: AssignRolesRequest): Promise<UserResponse> =>
    apiRequest<UserResponse>(`/api/users/${userId}/roles`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),

  updateStatus: (userId: string, enabled: boolean): Promise<UserResponse> =>
    apiRequest<UserResponse>(`/api/users/${userId}/status`, {
      method: 'PATCH',
      params: { enabled },
    }),

  softDelete: (userId: string): Promise<void> =>
    apiRequest<void>(`/api/users/${userId}`, { method: 'DELETE' }),

  hardDelete: (userId: string): Promise<void> =>
    apiRequest<void>(`/api/users/${userId}/hard`, { method: 'DELETE' }),
};

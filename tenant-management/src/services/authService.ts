import { apiRequest } from '@/lib/api/apiClient';
import type {
  AuthTokenResponse,
  LoginRequest,
  RegisterUserRequest,
  UserDetail,
  UserSummary,
} from '@/types/auth';

export const authService = {
  login: (payload: LoginRequest): Promise<AuthTokenResponse> =>
    apiRequest<AuthTokenResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
      tenantId: null,
    }),

  register: (payload: RegisterUserRequest): Promise<UserSummary> =>
    apiRequest<UserSummary>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
      tenantId: null,
    }),

  refreshToken: (): Promise<AuthTokenResponse> =>
    apiRequest<AuthTokenResponse>('/api/auth/refresh', {
      method: 'POST',
      tenantId: null,
    }),

  logout: (): Promise<void> =>
    apiRequest<void>('/api/auth/logout', {
      method: 'POST',
      skipAuthRefresh: true,
    }),

  getMe: (): Promise<UserDetail> =>
    apiRequest<UserDetail>('/api/auth/me', {
      method: 'GET',
      tenantId: null,
    }),
};

import { apiRequest, downloadReportAttachment, getApiBaseUrl } from '@/lib/api/apiClient';
import type { ExportFormat, PageResponse } from '@/types/api';
import type {
  TenantProvisioningEvent,
  TenantRegisterRequest,
  TenantReportResponse,
  TenantResponse,
  TenantStatus,
} from '@/types/tenant';

export interface ListTenantsParams {
  page?: number;
  size?: number;
  keyword?: string;
  status?: TenantStatus | '';
  sortBy?: string;
  sortDirection?: 'ASC' | 'DESC';
}

const SSE_EVENT_TYPES = [
  'CONNECTED',
  'PENDING',
  'PROVISIONING_STARTED',
  'SCHEMA_CREATED',
  'MIGRATIONS_APPLIED',
  'ROLES_SEEDED',
  'ADMIN_MIGRATED',
  'APPROVED',
  'ACTIVE',
  'PROVISIONING_FAILED',
  'HEARTBEAT',
] as const;

export const tenantService = {
  registerTenant: (payload: TenantRegisterRequest): Promise<TenantResponse> =>
    apiRequest<TenantResponse>('/api/tenants/register', {
      method: 'POST',
      body: JSON.stringify(payload),
      tenantId: null,
    }),

  getTenants: (params: ListTenantsParams = {}): Promise<PageResponse<TenantResponse>> =>
    apiRequest<PageResponse<TenantResponse>>('/api/tenants', {
      method: 'GET',
      params: {
        page: params.page ?? 0,
        size: params.size ?? 10,
        keyword: params.keyword,
        status: params.status || undefined,
        sortBy: params.sortBy ?? 'createdAt',
        sortDirection: params.sortDirection ?? 'DESC',
      },
      tenantId: null,
    }),

  getCurrentTenant: (tenantId?: string | null): Promise<TenantResponse> =>
    apiRequest<TenantResponse>('/api/tenants/me', {
      method: 'GET',
      tenantId,
    }),

  approveTenant: (tenantId: string): Promise<TenantResponse> =>
    apiRequest<TenantResponse>(`/api/tenants/${tenantId}/approve`, {
      method: 'POST',
      tenantId: null,
    }),

  activateTenant: (tenantId: string): Promise<TenantResponse> =>
    apiRequest<TenantResponse>(`/api/tenants/${tenantId}/activate`, {
      method: 'PATCH',
      tenantId: null,
    }),

  deactivateTenant: (tenantId: string): Promise<TenantResponse> =>
    apiRequest<TenantResponse>(`/api/tenants/${tenantId}/deactivate`, {
      method: 'PATCH',
      tenantId: null,
    }),

  suspendTenant: (tenantId: string): Promise<TenantResponse> =>
    apiRequest<TenantResponse>(`/api/tenants/${tenantId}/suspend`, {
      method: 'PATCH',
      tenantId: null,
    }),

  getPlatformReport: (includeDeleted = false): Promise<TenantReportResponse> =>
    apiRequest<TenantReportResponse>('/api/tenants/report', {
      method: 'GET',
      params: { includeDeleted },
      tenantId: null,
    }),

  exportPlatformReport: (format: ExportFormat, includeDeleted = false): Promise<void> =>
    downloadReportAttachment(
      '/api/tenants/report/export',
      { format, includeDeleted },
      `platform-tenant-report.${format}`
    ),

  subscribeToEvents: (
    onEvent: (stage: string, payload: TenantProvisioningEvent) => void,
    tenantId?: string,
    onError?: () => void
  ): (() => void) => {
    const path = tenantId ? `/api/tenants/${tenantId}/events` : '/api/tenants/events';
    const source = new EventSource(`${getApiBaseUrl()}${path}`, { withCredentials: true });

    SSE_EVENT_TYPES.forEach((eventName) => {
      source.addEventListener(eventName, (raw) => {
        if (eventName === 'CONNECTED' || eventName === 'HEARTBEAT') return;
        try {
          const parsed = JSON.parse((raw as MessageEvent).data) as TenantProvisioningEvent;
          onEvent(eventName, { ...parsed, stage: parsed.stage ?? (eventName as TenantProvisioningEvent['stage']) });
        } catch {
          // Ignore malformed event payloads
        }
      });
    });

    if (onError) {
      source.onerror = onError;
    }

    return () => source.close();
  },
};

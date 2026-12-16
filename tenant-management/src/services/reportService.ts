import { apiRequest, downloadReportAttachment } from '@/lib/api/apiClient';
import type { ExportFormat } from '@/types/api';
import type { TenantRbacReportResponse, UserAccessRow } from '@/types/identity';

export const reportService = {
  getRbacReport: (includeDeleted = false): Promise<TenantRbacReportResponse> =>
    apiRequest<TenantRbacReportResponse>('/api/reports/identity/rbac-matrix', {
      method: 'GET',
      params: { includeDeleted },
    }),

  getUsersAccessMatrix: (includeDeleted = false): Promise<UserAccessRow[]> =>
    apiRequest<UserAccessRow[]>('/api/reports/identity/users-summary', {
      method: 'GET',
      params: { includeDeleted },
    }),

  exportRbacReport: (format: ExportFormat, includeDeleted = false): Promise<void> =>
    downloadReportAttachment(
      '/api/reports/identity/rbac-matrix/export',
      { format, includeDeleted },
      `tenant-rbac-report.${format}`
    ),
};

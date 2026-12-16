import type { ApiResponse, ProblemDetail } from '@/types/api';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '';

export class ApiProblemError extends Error {
  readonly status: number;
  readonly errorCode?: string;
  readonly violations?: Record<string, string>;
  readonly problem?: ProblemDetail;

  constructor(message: string, status: number, problem?: ProblemDetail) {
    super(message);
    this.name = 'ApiProblemError';
    this.status = status;
    this.errorCode = problem?.errorCode;
    this.violations = problem?.violations;
    this.problem = problem;
  }
}

export interface RequestOptions extends RequestInit {
  tenantId?: string | null;
  companyCode?: string | null;
  params?: Record<string, string | number | boolean | undefined | null>;
  skipAuthRefresh?: boolean;
}

let inFlightRefresh: Promise<boolean> | null = null;

async function trySingleFlightRefresh(): Promise<boolean> {
  if (!inFlightRefresh) {
    inFlightRefresh = fetch(`${API_BASE_URL}/api/auth/refresh`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-API-Version': 'v1',
      },
      credentials: 'include',
    })
      .then((res) => res.ok)
      .catch(() => false)
      .finally(() => {
        inFlightRefresh = null;
      });
  }
  return inFlightRefresh;
}

function buildUrl(endpoint: string, params?: RequestOptions['params']): string {
  let url = `${API_BASE_URL}${endpoint}`;
  if (!params) return url;

  const searchParams = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      searchParams.append(key, String(value));
    }
  });
  const queryString = searchParams.toString();
  if (queryString) {
    url += `?${queryString}`;
  }
  return url;
}

function buildHeaders(options: RequestOptions): Record<string, string> {
  const headers: Record<string, string> = {
    'X-API-Version': 'v1',
    ...(options.headers as Record<string, string> | undefined),
  };
  if (options.body && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  const activeTenantId = options.tenantId ?? localStorage.getItem('tenantcore_active_tenant_id');
  if (activeTenantId) {
    headers['X-Tenant-Id'] = activeTenantId;
  }
  if (options.companyCode) {
    headers['X-Company-Code'] = options.companyCode;
  }
  return headers;
}

async function parseProblem(response: Response): Promise<ApiProblemError> {
  let message = `HTTP ${response.status}: ${response.statusText}`;
  let problem: ProblemDetail | undefined;
  try {
    const json = (await response.json()) as ProblemDetail;
    if (json && typeof json === 'object') {
      problem = json;
      const violationText = json.violations
        ? Object.entries(json.violations)
            .map(([field, msg]) => `${field}: ${msg}`)
            .join('; ')
        : '';
      message = json.detail || json.title || message;
      if (violationText) {
        message = `${message} (${violationText})`;
      }
    }
  } catch {
    // Keep fallback status error message
  }
  return new ApiProblemError(message, response.status, problem);
}

/**
 * Typed HTTP client enforcing {@code X-API-Version: v1}, HttpOnly cookie credentials,
 * {@code ApiResponse<T>} unwrapping, RFC 9457 {@code ProblemDetail} mapping, and single-flight
 * refresh-token recovery on 401.
 */
export async function apiRequest<T>(endpoint: string, options: RequestOptions = {}): Promise<T> {
  const { params, skipAuthRefresh, tenantId: _tid, companyCode: _cc, ...fetchOptions } = options;
  const url = buildUrl(endpoint, params);
  const headers = buildHeaders(options);

  let response = await fetch(url, {
    ...fetchOptions,
    headers,
    credentials: 'include',
  });

  if (
    response.status === 401 &&
    !skipAuthRefresh &&
    !endpoint.startsWith('/api/auth/login') &&
    !endpoint.startsWith('/api/auth/refresh')
  ) {
    const refreshed = await trySingleFlightRefresh();
    if (refreshed) {
      response = await fetch(url, {
        ...fetchOptions,
        headers,
        credentials: 'include',
      });
    }
  }

  if (!response.ok) {
    throw await parseProblem(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) {
    return undefined as T;
  }

  const parsed = JSON.parse(text) as ApiResponse<T> | T;
  if (
    parsed &&
    typeof parsed === 'object' &&
    'success' in parsed &&
    'data' in parsed
  ) {
    return (parsed as ApiResponse<T>).data;
  }
  return parsed as T;
}

export async function downloadReportAttachment(
  endpoint: string,
  params: RequestOptions['params'],
  fallbackFilename: string
): Promise<void> {
  const url = buildUrl(endpoint, params);
  const headers = buildHeaders({});

  let response = await fetch(url, {
    method: 'GET',
    headers,
    credentials: 'include',
  });

  if (response.status === 401) {
    const refreshed = await trySingleFlightRefresh();
    if (refreshed) {
      response = await fetch(url, { method: 'GET', headers, credentials: 'include' });
    }
  }

  if (!response.ok) {
    throw await parseProblem(response);
  }

  const blob = await response.blob();
  const disposition = response.headers.get('Content-Disposition');
  const match = disposition?.match(/filename="?([^"]+)"?/i);
  const filename = match?.[1] || fallbackFilename;

  const objectUrl = URL.createObjectURL(blob);
  try {
    const anchor = document.createElement('a');
    anchor.href = objectUrl;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

export function getApiBaseUrl(): string {
  return API_BASE_URL;
}

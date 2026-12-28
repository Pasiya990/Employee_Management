import { buildApiUrl } from '@/config/env';
import { CSRF_HEADER_NAME, fetchCsrfToken } from '@/lib/csrf';
import type { ApiErrorBody } from '@/types/api';

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

type UnauthorizedHandler = () => void;
let onUnauthorized: UnauthorizedHandler | null = null;

/** Registers a centralized handler invoked on HTTP 401 for authenticated API calls. */
export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  onUnauthorized = handler;
}

const SKIP_UNAUTHORIZED_PATHS = new Set(['/api/v1/auth/login', '/api/v1/auth/me']);

export class ApiError extends Error {
  readonly status: number;
  readonly details?: string[];

  constructor(status: number, message: string, details?: string[]) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.details = details;
  }
}

export interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  /** Skip automatic CSRF header injection (not recommended for mutating calls). */
  skipCsrf?: boolean;
}

async function parseErrorResponse(response: Response): Promise<ApiError> {
  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('application/json')) {
    try {
      const data = (await response.json()) as Partial<ApiErrorBody>;
      return new ApiError(
        response.status,
        data.error ?? `Request failed (${response.status})`,
        data.details,
      );
    } catch {
      // Fall through to generic error
    }
  }
  return new ApiError(response.status, `Request failed (${response.status})`);
}

async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase();
  const isFormData = options.body instanceof FormData;
  const headers = new Headers(options.headers);

  if (!headers.has('Accept')) {
    headers.set('Accept', 'application/json');
  }

  let body: BodyInit | undefined;
  if (options.body !== undefined) {
    if (isFormData) {
      body = options.body as FormData;
    } else if (typeof options.body === 'string') {
      body = options.body;
      if (!headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
      }
    } else {
      body = JSON.stringify(options.body);
      if (!headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
      }
    }
  }

  if (MUTATING_METHODS.has(method) && !options.skipCsrf) {
    const token = await fetchCsrfToken();
    headers.set(CSRF_HEADER_NAME, token);
  }

  const response = await fetch(buildApiUrl(path), {
    ...options,
    method,
    headers,
    body,
    credentials: 'include',
  });

  if (!response.ok) {
    if (response.status === 401 && !SKIP_UNAUTHORIZED_PATHS.has(path) && onUnauthorized) {
      onUnauthorized();
    }
    throw await parseErrorResponse(response);
  }

  if (response.status === 204 || response.status === 205) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('application/json')) {
    return (await response.json()) as T;
  }

  return undefined as T;
}

export const apiClient = {
  get: <T>(path: string, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'GET' }),

  post: <T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'POST', body }),

  put: <T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'PUT', body }),

  patch: <T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'PATCH', body }),

  delete: <T>(path: string, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'DELETE' }),

  /** Downloads a binary resource as a Blob while preserving session cookies and 401 handling. */
  downloadBlob: async (path: string): Promise<{ blob: Blob; filename: string | null }> => {
    const response = await fetch(buildApiUrl(path), {
      method: 'GET',
      credentials: 'include',
    });

    if (!response.ok) {
      if (response.status === 401 && onUnauthorized) {
        onUnauthorized();
      }
      throw await parseErrorResponse(response);
    }

    const disposition = response.headers.get('content-disposition') ?? '';
    let filename: string | null = null;
    const utf8Match = disposition.match(/filename\*=UTF-8''([^;\n]+)/i);
    if (utf8Match?.[1]) {
      try {
        filename = decodeURIComponent(utf8Match[1]);
      } catch {
        filename = utf8Match[1];
      }
    } else {
      const plainMatch = disposition.match(/filename="?([^";\n]+)"?/i);
      if (plainMatch?.[1]) {
        filename = plainMatch[1];
      }
    }

    const blob = await response.blob();
    return { blob, filename };
  },
};

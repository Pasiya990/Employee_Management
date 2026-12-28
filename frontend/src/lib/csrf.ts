import { buildApiUrl } from '@/config/env';
import type { CsrfResponse } from '@/types/api';

const CSRF_COOKIE_NAME = 'XSRF-TOKEN';
export const CSRF_HEADER_NAME = 'X-XSRF-TOKEN';

let cachedToken: string | null = null;
let inflightFetch: Promise<string> | null = null;

function readCookie(name: string): string | null {
  const cookies = document.cookie ? document.cookie.split('; ') : [];
  for (const cookie of cookies) {
    const idx = cookie.indexOf('=');
    if (idx === -1) continue;
    const key = cookie.slice(0, idx);
    if (key === name) {
      return decodeURIComponent(cookie.slice(idx + 1));
    }
  }
  return null;
}

export function clearCsrfToken(): void {
  cachedToken = null;
}

export function getCachedCsrfToken(): string | null {
  return readCookie(CSRF_COOKIE_NAME) ?? cachedToken;
}

/**
 * Fetches a fresh CSRF token from GET /api/v1/auth/csrf.
 * Backend sets the XSRF-TOKEN cookie and returns { token }.
 */
export async function fetchCsrfToken(force = false): Promise<string> {
  if (!force) {
    const existing = getCachedCsrfToken();
    if (existing) {
      cachedToken = existing;
      return existing;
    }
  }

  if (inflightFetch) {
    return inflightFetch;
  }

  inflightFetch = (async () => {
    const response = await fetch(buildApiUrl('/api/v1/auth/csrf'), {
      method: 'GET',
      credentials: 'include',
      headers: {
        Accept: 'application/json',
      },
    });
    if (!response.ok) {
      throw new Error(`Failed to fetch CSRF token (${response.status})`);
    }
    const data = (await response.json()) as CsrfResponse;
    cachedToken = data.token;
    return data.token;
  })().finally(() => {
    inflightFetch = null;
  });

  return inflightFetch;
}

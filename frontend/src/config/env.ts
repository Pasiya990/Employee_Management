const rawBaseUrl = (import.meta.env.VITE_API_BASE_URL ?? '').trim();

export const env = {
  /** Base origin for API calls. Empty string uses same-origin (Vite dev proxy). */
  apiBaseUrl: rawBaseUrl.replace(/\/+$/, ''),
  apiPrefix: '/api/v1',
} as const;

export function buildApiUrl(path: string): string {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  return `${env.apiBaseUrl}${normalizedPath}`;
}

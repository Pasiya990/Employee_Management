import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { Loader2 } from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { UnauthorizedPage } from '@/pages/UnauthorizedPage';

function FullScreenSpinner() {
  return (
    <div
      className="flex min-h-screen flex-col items-center justify-center gap-3 bg-slate-50"
      role="status"
      aria-live="polite"
    >
      <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      <p className="text-sm text-slate-600">Checking session…</p>
    </div>
  );
}

/** Protects routes that require an authenticated backend session. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { isAuthenticated, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <FullScreenSpinner />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  return <>{children}</>;
}

/** Prevents authenticated users from unnecessarily returning to /login. */
export function RedirectIfAuthenticated({ children }: { children: ReactNode }) {
  const { isAuthenticated, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <FullScreenSpinner />;
  }

  if (isAuthenticated) {
    const from = (location.state as { from?: string } | null)?.from ?? '/';
    return <Navigate to={from} replace />;
  }

  return <>{children}</>;
}

/**
 * Usability-only guard based on user.permissions from GET /api/v1/auth/me.
 * Backend authorization remains authoritative.
 */
export function RequirePermission({
  permission,
  children,
}: {
  permission: string;
  children: ReactNode;
}) {
  const { hasPermission } = useAuth();

  if (!hasPermission(permission)) {
    return <UnauthorizedPage requiredPermission={permission} />;
  }

  return <>{children}</>;
}

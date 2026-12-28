import { Link } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';

interface UnauthorizedPageProps {
  requiredPermission?: string;
}

export function UnauthorizedPage({ requiredPermission }: UnauthorizedPageProps) {
  return (
    <div className="mx-auto flex min-h-[60vh] max-w-md flex-col items-center justify-center px-4 text-center">
      <div className="flex h-12 w-12 items-center justify-center rounded-full bg-amber-50 text-amber-600">
        <ShieldAlert className="h-6 w-6" />
      </div>
      <h1 className="mt-4 text-2xl font-bold tracking-tight text-slate-900">Access restricted</h1>
      <p className="mt-2 text-sm text-slate-600">
        Your account does not have permission to view this page.
      </p>
      {requiredPermission && (
        <p className="mt-2 rounded-md bg-slate-100 px-2.5 py-1 font-mono text-xs text-slate-700">
          Required: {requiredPermission}
        </p>
      )}
      <Link
        to="/"
        className="mt-6 rounded-lg bg-brand-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-brand-700"
      >
        Back to dashboard
      </Link>
    </div>
  );
}

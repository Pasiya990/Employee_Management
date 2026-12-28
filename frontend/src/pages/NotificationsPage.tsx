import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCheck, ExternalLink, Loader2 } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

interface NotificationView {
  id: number;
  notificationType: string;
  title: string;
  message: string;
  resourceType: string | null;
  resourceId: number | null;
  createdAt: string;
  readAt: string | null;
}

interface UnreadCountResponse {
  unreadCount: number;
}

interface MarkAllReadResponse {
  updatedCount: number;
}

export function NotificationsPage() {
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);

  const listQuery = useQuery({
    queryKey: ['notifications', 'list', page],
    queryFn: () =>
      apiClient.get<PageResponse<NotificationView>>(
        `/api/v1/notifications?page=${page}&size=${PAGE_SIZE}`,
      ),
  });

  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count'],
    queryFn: () => apiClient.get<UnreadCountResponse>('/api/v1/notifications/unread-count'),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const markReadMutation = useMutation({
    mutationFn: (id: number) =>
      apiClient.patch<NotificationView>(`/api/v1/notifications/${id}/read`),
    onSuccess: () => {
      invalidate();
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Failed to mark as read',
        message: err instanceof ApiError ? err.message : 'Unable to update notification.',
      });
    },
  });

  const markAllMutation = useMutation({
    mutationFn: () => apiClient.patch<MarkAllReadResponse>('/api/v1/notifications/read-all'),
    onSuccess: (res) => {
      invalidate();
      pushToast({
        variant: 'success',
        title: 'Notifications marked as read',
        message: `${res.updatedCount} notification(s) updated.`,
      });
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Action failed',
        message: err instanceof ApiError ? err.message : 'Unable to mark all as read.',
      });
    },
  });

  const resolveResourceLink = (n: NotificationView): string | null => {
    if (!n.resourceType || !n.resourceId) return null;
    switch (n.resourceType.toUpperCase()) {
      case 'EMPLOYEE':
        return hasPermission('EMPLOYEE_VIEW') ? `/employees/${n.resourceId}` : null;
      case 'DEPARTMENT':
        return hasPermission('DEPARTMENT_VIEW') ? `/departments/${n.resourceId}` : null;
      case 'PROJECT':
        return hasPermission('PROJECT_VIEW') ? `/projects/${n.resourceId}` : null;
      case 'TASK':
        return hasPermission('TASK_VIEW') ? `/tasks/${n.resourceId}` : null;
      case 'DOCUMENT':
        return `/documents/${n.resourceId}`;
      case 'PERFORMANCE_REVIEW':
        return hasPermission('PERFORMANCE_VIEW') ? `/performance/reviews/${n.resourceId}` : null;
      default:
        return null;
    }
  };

  const unreadCount = unreadQuery.data?.unreadCount ?? 0;
  const data = listQuery.data;
  const rows = data?.content ?? [];

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Notifications</h1>
          <p className="mt-1 text-sm text-slate-600">
            {unreadCount} unread notification{unreadCount === 1 ? '' : 's'}.
          </p>
        </div>
        <button
          type="button"
          disabled={unreadCount === 0 || markAllMutation.isPending}
          onClick={() => markAllMutation.mutate()}
          className="inline-flex items-center justify-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
        >
          <CheckCheck className="h-4 w-4" />
          Mark all as read
        </button>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {listQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : listQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {listQuery.error instanceof ApiError
              ? listQuery.error.message
              : 'Failed to load notifications.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <Bell className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No notifications yet</p>
            <p className="mt-1 text-xs text-slate-500">
              Notifications generated by the backend will appear here.
            </p>
          </div>
        ) : (
          <>
            <ul className="divide-y divide-slate-100">
              {rows.map((n) => {
                const link = resolveResourceLink(n);
                const unread = !n.readAt;
                return (
                  <li
                    key={n.id}
                    className={`flex flex-col gap-3 p-4 transition sm:flex-row sm:items-start sm:justify-between ${
                      unread ? 'bg-brand-50/30' : 'bg-white'
                    }`}
                  >
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center gap-2">
                        {unread && (
                          <span
                            className="h-2 w-2 shrink-0 rounded-full bg-brand-600"
                            aria-label="Unread"
                          />
                        )}
                        <p className="text-sm font-semibold text-slate-900">{n.title}</p>
                        <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] text-slate-600">
                          {n.notificationType}
                        </span>
                      </div>
                      <p className="mt-1 text-sm text-slate-600">{n.message}</p>
                      <p className="mt-1.5 text-xs text-slate-400">
                        {new Date(n.createdAt).toLocaleString()}
                        {n.readAt ? ` · Read ${new Date(n.readAt).toLocaleString()}` : ''}
                      </p>
                    </div>

                    <div className="flex shrink-0 items-center gap-2">
                      {link && (
                        <Link
                          to={link}
                          className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                        >
                          <ExternalLink className="h-3.5 w-3.5" />
                          Open
                        </Link>
                      )}
                      {unread && (
                        <button
                          type="button"
                          disabled={markReadMutation.isPending}
                          onClick={() => markReadMutation.mutate(n.id)}
                          className="rounded-md bg-slate-900 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-60"
                        >
                          Mark read
                        </button>
                      )}
                    </div>
                  </li>
                );
              })}
            </ul>
            {data && (
              <Pagination
                page={data.number}
                totalPages={data.totalPages}
                totalElements={data.totalElements}
                size={data.size}
                onPageChange={setPage}
              />
            )}
          </>
        )}
      </div>
    </div>
  );
}

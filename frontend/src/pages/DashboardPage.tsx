import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  ArrowRight,
  Bell,
  Building2,
  CheckSquare,
  FolderKanban,
  Loader2,
  Users,
  Briefcase,
  Mail,
  IdCard,
} from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { apiClient } from '@/lib/apiClient';
import { navItems } from '@/components/layout/navConfig';
import type { PageResponse } from '@/types/api';

interface UnreadCountResponse {
  unreadCount: number;
}

interface NotificationItem {
  id: number;
  notificationType: string;
  title: string;
  message: string;
  createdAt: string;
  readAt: string | null;
}

interface SummaryCardProps {
  label: string;
  value: number | undefined;
  loading: boolean;
  error: boolean;
  to: string;
  icon: typeof Users;
}

function SummaryCard({ label, value, loading, error, to, icon: Icon }: SummaryCardProps) {
  return (
    <Link
      to={to}
      className="group flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-brand-200 hover:shadow-md"
    >
      <div className="flex items-center justify-between">
        <p className="text-xs font-medium tracking-wide text-slate-500 uppercase">{label}</p>
        <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-brand-50 text-brand-600 transition group-hover:bg-brand-100">
          <Icon className="h-4 w-4" />
        </div>
      </div>
      <div className="mt-3 flex items-end justify-between">
        {loading ? (
          <Loader2 className="h-5 w-5 animate-spin text-slate-400" />
        ) : error ? (
          <span className="text-sm font-medium text-slate-400">Unavailable</span>
        ) : (
          <p className="text-2xl font-bold tracking-tight text-slate-900">{value ?? 0}</p>
        )}
        <ArrowRight className="h-4 w-4 text-slate-400 transition group-hover:translate-x-0.5 group-hover:text-brand-600" />
      </div>
    </Link>
  );
}

export function DashboardPage() {
  const { user, hasPermission } = useAuth();

  const canViewEmployees = hasPermission('EMPLOYEE_VIEW');
  const canViewDepartments = hasPermission('DEPARTMENT_VIEW');
  const canViewProjects = hasPermission('PROJECT_VIEW');
  const canViewTasks = hasPermission('TASK_VIEW');

  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count'],
    queryFn: () => apiClient.get<UnreadCountResponse>('/api/v1/notifications/unread-count'),
  });

  const employeesQuery = useQuery({
    queryKey: ['employees', 'count'],
    queryFn: () => apiClient.get<PageResponse<unknown>>('/api/v1/employees?page=0&size=1'),
    enabled: canViewEmployees,
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments', 'count'],
    queryFn: () =>
      apiClient.get<PageResponse<unknown>>('/api/v1/departments?active=true&page=0&size=1'),
    enabled: canViewDepartments,
  });

  const projectsQuery = useQuery({
    queryKey: ['projects', 'count'],
    queryFn: () => apiClient.get<PageResponse<unknown>>('/api/v1/projects?page=0&size=1'),
    enabled: canViewProjects,
  });

  const tasksQuery = useQuery({
    queryKey: ['tasks', 'count'],
    queryFn: () => apiClient.get<PageResponse<unknown>>('/api/v1/tasks?page=0&size=1'),
    enabled: canViewTasks,
  });

  const recentNotificationsQuery = useQuery({
    queryKey: ['notifications', 'recent'],
    queryFn: () =>
      apiClient.get<PageResponse<NotificationItem>>('/api/v1/notifications?page=0&size=5'),
  });

  const quickLinks = navItems.filter(
    (item) =>
      item.path !== '/' && (!item.requiredPermission || hasPermission(item.requiredPermission)),
  );

  const notifications = recentNotificationsQuery.data?.content ?? [];

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      {/* Welcome header */}
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              Welcome back, {user?.firstName} {user?.lastName}
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              {user?.jobTitle ?? 'Team Member'}
              {user?.department ? ` · ${user.department.name}` : ''}
            </p>
          </div>
          <span className="inline-flex w-fit items-center rounded-full bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700">
            {user?.employmentStatus ?? 'ACTIVE'}
          </span>
        </div>

        <div className="mt-5 grid gap-3 border-t border-slate-100 pt-4 text-sm text-slate-600 sm:grid-cols-3">
          <div className="flex items-center gap-2">
            <IdCard className="h-4 w-4 text-slate-400" />
            <span>{user?.employeeNumber ?? '—'}</span>
          </div>
          <div className="flex items-center gap-2 truncate">
            <Mail className="h-4 w-4 shrink-0 text-slate-400" />
            <span className="truncate">{user?.email ?? '—'}</span>
          </div>
          <div className="flex items-center gap-2">
            <Briefcase className="h-4 w-4 text-slate-400" />
            <span>{user?.department?.name ?? 'No department assigned'}</span>
          </div>
        </div>
      </section>

      {/* Summary cards (backed by real backend endpoints only) */}
      <section aria-label="Overview metrics">
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5">
          <SummaryCard
            label="Unread Alerts"
            value={unreadQuery.data?.unreadCount}
            loading={unreadQuery.isLoading}
            error={unreadQuery.isError}
            to="/notifications"
            icon={Bell}
          />
          {canViewEmployees && (
            <SummaryCard
              label="Employees"
              value={employeesQuery.data?.totalElements}
              loading={employeesQuery.isLoading}
              error={employeesQuery.isError}
              to="/employees"
              icon={Users}
            />
          )}
          {canViewDepartments && (
            <SummaryCard
              label="Departments"
              value={departmentsQuery.data?.totalElements}
              loading={departmentsQuery.isLoading}
              error={departmentsQuery.isError}
              to="/departments"
              icon={Building2}
            />
          )}
          {canViewProjects && (
            <SummaryCard
              label="Projects"
              value={projectsQuery.data?.totalElements}
              loading={projectsQuery.isLoading}
              error={projectsQuery.isError}
              to="/projects"
              icon={FolderKanban}
            />
          )}
          {canViewTasks && (
            <SummaryCard
              label="Tasks"
              value={tasksQuery.data?.totalElements}
              loading={tasksQuery.isLoading}
              error={tasksQuery.isError}
              to="/tasks"
              icon={CheckSquare}
            />
          )}
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Quick navigation */}
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-2">
          <h2 className="text-base font-semibold text-slate-900">Quick Access</h2>
          <p className="mt-0.5 text-xs text-slate-500">
            Modules available for your granted permissions.
          </p>
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            {quickLinks.map((item) => {
              const Icon = item.icon;
              return (
                <Link
                  key={item.path}
                  to={item.path}
                  className="group flex items-center justify-between rounded-lg border border-slate-200 p-3.5 transition hover:border-brand-300 hover:bg-brand-50/40"
                >
                  <div className="flex items-center gap-3">
                    <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-slate-100 text-slate-600 transition group-hover:bg-brand-100 group-hover:text-brand-700">
                      <Icon className="h-4.5 w-4.5" />
                    </div>
                    <span className="text-sm font-medium text-slate-900">{item.label}</span>
                  </div>
                  <ArrowRight className="h-4 w-4 text-slate-400 transition group-hover:translate-x-0.5 group-hover:text-brand-600" />
                </Link>
              );
            })}
          </div>
        </section>

        {/* Recent notifications (real API) */}
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900">Recent Notifications</h2>
            <Link
              to="/notifications"
              className="text-xs font-medium text-brand-600 hover:text-brand-700"
            >
              View all
            </Link>
          </div>

          <div className="mt-4">
            {recentNotificationsQuery.isLoading ? (
              <div className="flex items-center justify-center py-8">
                <Loader2 className="h-5 w-5 animate-spin text-slate-400" />
              </div>
            ) : recentNotificationsQuery.isError ? (
              <p className="py-6 text-center text-sm text-slate-500">
                Unable to load notifications.
              </p>
            ) : notifications.length === 0 ? (
              <div className="rounded-lg border border-dashed border-slate-200 py-8 text-center">
                <Bell className="mx-auto h-6 w-6 text-slate-300" />
                <p className="mt-2 text-sm text-slate-500">No notifications yet.</p>
              </div>
            ) : (
              <ul className="divide-y divide-slate-100">
                {notifications.map((item) => (
                  <li key={item.id} className="py-3 first:pt-0 last:pb-0">
                    <div className="flex items-start justify-between gap-2">
                      <p className="text-sm font-medium text-slate-900">{item.title}</p>
                      {!item.readAt && (
                        <span className="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-brand-600" />
                      )}
                    </div>
                    <p className="mt-0.5 line-clamp-2 text-xs text-slate-600">{item.message}</p>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>
      </div>
    </div>
  );
}

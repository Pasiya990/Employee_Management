import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckSquare, Eye, Loader2, Plus, Search } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import {
  TASK_PRIORITIES,
  TASK_STATUSES,
  type CreateTaskRequest,
  type ProjectView,
  type TaskPriority,
  type TaskView,
} from '@/types/work';
import type { DepartmentView, EmployeeView } from '@/types/hr';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

export function TasksPage() {
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canCreate = hasPermission('TASK_CREATE');
  const canViewDepartments = hasPermission('DEPARTMENT_VIEW');
  const canViewProjects = hasPermission('PROJECT_VIEW');
  const canViewEmployees = hasPermission('EMPLOYEE_VIEW');

  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [priorityFilter, setPriorityFilter] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [projectFilter, setProjectFilter] = useState('');
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);

  const [form, setForm] = useState<CreateTaskRequest>({
    code: '',
    name: '',
    description: '',
    projectId: null,
    ownerDepartmentId: 0,
    collaboratingDepartmentIds: [],
    assigneeEmployeeIds: [],
    taskLeadEmployeeId: null,
    dueDate: null,
    priority: 'MEDIUM',
  });
  const [formError, setFormError] = useState<{ message: string; details?: string[] } | null>(null);

  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (search) params.set('search', search);
  if (statusFilter) params.set('status', statusFilter);
  if (priorityFilter) params.set('priority', priorityFilter);
  if (departmentFilter) params.set('departmentId', departmentFilter);
  if (projectFilter) params.set('projectId', projectFilter);

  const tasksQuery = useQuery({
    queryKey: [
      'tasks',
      { page, search, statusFilter, priorityFilter, departmentFilter, projectFilter },
    ],
    queryFn: () => apiClient.get<PageResponse<TaskView>>(`/api/v1/tasks?${params}`),
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments', 'all-active'],
    queryFn: () =>
      apiClient.get<PageResponse<DepartmentView>>('/api/v1/departments?active=true&page=0&size=100'),
    enabled: canViewDepartments,
  });

  const projectsQuery = useQuery({
    queryKey: ['projects', 'all-active'],
    queryFn: () => apiClient.get<PageResponse<ProjectView>>('/api/v1/projects?page=0&size=100'),
    enabled: canViewProjects,
  });

  const employeesQuery = useQuery({
    queryKey: ['employees', 'active-picker'],
    queryFn: () =>
      apiClient.get<PageResponse<EmployeeView>>('/api/v1/employees?status=ACTIVE&page=0&size=100'),
    enabled: canViewEmployees && createOpen,
  });

  const createMutation = useMutation({
    mutationFn: (payload: CreateTaskRequest) => apiClient.post<TaskView>('/api/v1/tasks', payload),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      pushToast({
        variant: 'success',
        title: 'Task created',
        message: `${created.name} (${created.code})`,
      });
      setCreateOpen(false);
      setFormError(null);
    },
    onError: (err) => {
      if (err instanceof ApiError) {
        setFormError({ message: err.message, details: err.details });
      } else {
        setFormError({ message: 'Failed to create task.' });
      }
    },
  });

  const handleCreateSubmit = (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!form.ownerDepartmentId) {
      setFormError({ message: 'Please select an owning department.' });
      return;
    }
    // Always exclude ownerDepartmentId from collaboratingDepartmentIds for consistency with backend collaboration()
    const collaborators = form.collaboratingDepartmentIds.filter(
      (id) => id !== form.ownerDepartmentId,
    );
    createMutation.mutate({
      ...form,
      description: form.description?.trim() || undefined,
      projectId: form.projectId || null,
      collaboratingDepartmentIds: collaborators,
      taskLeadEmployeeId: form.taskLeadEmployeeId || null,
      dueDate: form.dueDate || null,
    });
  };

  const departments = departmentsQuery.data?.content ?? [];
  const projects = projectsQuery.data?.content ?? [];
  const employees = employeesQuery.data?.content ?? [];
  const data = tasksQuery.data;
  const rows = data?.content ?? [];

  const deptNameById = new Map(departments.map((d) => [d.id, d.name]));
  const projectCodeById = new Map(projects.map((p) => [p.id, p.code]));

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Tasks</h1>
          <p className="mt-1 text-sm text-slate-600">
            Project-linked and independent operational tasks.
          </p>
        </div>
        {canCreate && (
          <button
            type="button"
            onClick={() => {
              setFormError(null);
              setCreateOpen(true);
            }}
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700"
          >
            <Plus className="h-4 w-4" />
            New Task
          </button>
        )}
      </div>

      {/* Filters */}
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            setPage(0);
            setSearch(searchInput.trim());
          }}
          className="grid gap-3 sm:grid-cols-2 lg:grid-cols-6"
        >
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search code or name"
              className="w-full rounded-lg border border-slate-300 py-2 pr-3 pl-9 text-sm"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            aria-label="Filter by task status"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">All statuses</option>
            {TASK_STATUSES.map((s) => (
              <option key={s} value={s}>
                {s.replace(/_/g, ' ')}
              </option>
            ))}
          </select>
          <select
            value={priorityFilter}
            onChange={(e) => {
              setPriorityFilter(e.target.value);
              setPage(0);
            }}
            aria-label="Filter by priority"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">All priorities</option>
            {TASK_PRIORITIES.map((p) => (
              <option key={p} value={p}>
                {p}
              </option>
            ))}
          </select>
          {canViewDepartments && (
            <select
              value={departmentFilter}
              onChange={(e) => {
                setDepartmentFilter(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by department"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">All depts</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name}
                </option>
              ))}
            </select>
          )}
          <button
            type="submit"
            className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
          >
            Apply
          </button>
        </form>
        {canViewProjects && projects.length > 0 && (
          <div className="mt-3 flex items-center gap-2">
            <label htmlFor="task-project-filter" className="text-xs font-medium text-slate-500">
              Project:
            </label>
            <select
              id="task-project-filter"
              value={projectFilter}
              onChange={(e) => {
                setProjectFilter(e.target.value);
                setPage(0);
              }}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs"
            >
              <option value="">All projects (including standalone)</option>
              {projects.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.code} — {p.name}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>

      {/* Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {tasksQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : tasksQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {tasksQuery.error instanceof ApiError
              ? tasksQuery.error.message
              : 'Failed to load tasks.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <CheckSquare className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No tasks found</p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-3">Code</th>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Project</th>
                    <th className="px-4 py-3">Owner Dept</th>
                    <th className="px-4 py-3">Priority</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Due</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((t) => (
                    <tr key={t.id} className="transition hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs text-slate-700">{t.code}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{t.name}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {t.projectId ? (projectCodeById.get(t.projectId) ?? `#${t.projectId}`) : 'Standalone'}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {deptNameById.get(t.ownerDepartmentId) ?? `Dept #${t.ownerDepartmentId}`}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={t.priority} />
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={t.status} />
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">{t.dueDate ?? '—'}</td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/tasks/${t.id}`}
                          className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          View
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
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

      {/* Create Task Modal */}
      <Modal
        open={createOpen}
        title="Create Task"
        onClose={() => setCreateOpen(false)}
        maxWidth="max-w-xl"
      >
        <form onSubmit={handleCreateSubmit} className="space-y-4">
          {formError && (
            <div className="rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-800">
              <p className="font-medium">{formError.message}</p>
              {formError.details && (
                <ul className="mt-1 list-inside list-disc text-xs">
                  {formError.details.map((d) => (
                    <li key={d}>{d}</li>
                  ))}
                </ul>
              )}
            </div>
          )}

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-medium text-slate-700">Task Code *</label>
              <input
                type="text"
                required
                maxLength={50}
                value={form.code}
                onChange={(e) => setForm({ ...form, code: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Priority *</label>
              <select
                value={form.priority}
                onChange={(e) => setForm({ ...form, priority: e.target.value as TaskPriority })}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                {TASK_PRIORITIES.map((p) => (
                  <option key={p} value={p}>
                    {p}
                  </option>
                ))}
              </select>
            </div>
            <div className="sm:col-span-2">
              <label className="block text-xs font-medium text-slate-700">Task Name *</label>
              <input
                type="text"
                required
                maxLength={200}
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Owning Department *</label>
              <select
                required
                value={form.ownerDepartmentId || ''}
                onChange={(e) => setForm({ ...form, ownerDepartmentId: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">Select department</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.name} ({d.code})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Project (optional)</label>
              <select
                value={form.projectId ?? ''}
                onChange={(e) =>
                  setForm({ ...form, projectId: e.target.value ? Number(e.target.value) : null })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">Standalone task</option>
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.code} — {p.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Due Date</label>
              <input
                type="date"
                value={form.dueDate ?? ''}
                onChange={(e) => setForm({ ...form, dueDate: e.target.value || null })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">
                Task Lead (must be an assignee)
              </label>
              <select
                value={form.taskLeadEmployeeId ?? ''}
                onChange={(e) =>
                  setForm({
                    ...form,
                    taskLeadEmployeeId: e.target.value ? Number(e.target.value) : null,
                  })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">None</option>
                {employees
                  .filter((e) => form.assigneeEmployeeIds.includes(e.id))
                  .map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.firstName} {e.lastName}
                    </option>
                  ))}
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">
              Collaborating Departments
            </label>
            <div className="mt-1.5 flex max-h-24 flex-wrap gap-2 overflow-y-auto rounded-lg border border-slate-200 p-2">
              {departments
                .filter((d) => d.id !== form.ownerDepartmentId)
                .map((d) => {
                  const selected = form.collaboratingDepartmentIds.includes(d.id);
                  return (
                    <button
                      key={d.id}
                      type="button"
                      onClick={() =>
                        setForm((prev) => ({
                          ...prev,
                          collaboratingDepartmentIds: selected
                            ? prev.collaboratingDepartmentIds.filter((x) => x !== d.id)
                            : [...prev.collaboratingDepartmentIds, d.id],
                        }))
                      }
                      className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                        selected
                          ? 'border-brand-600 bg-brand-50 text-brand-700'
                          : 'border-slate-200 text-slate-700'
                      }`}
                    >
                      {d.name}
                    </button>
                  );
                })}
            </div>
          </div>

          {canViewEmployees && (
            <div>
              <label className="block text-xs font-medium text-slate-700">Assignees</label>
              <div className="mt-1.5 flex max-h-28 flex-wrap gap-2 overflow-y-auto rounded-lg border border-slate-200 p-2">
                {employees.map((e) => {
                  const selected = form.assigneeEmployeeIds.includes(e.id);
                  return (
                    <button
                      key={e.id}
                      type="button"
                      onClick={() =>
                        setForm((prev) => {
                          const next = selected
                            ? prev.assigneeEmployeeIds.filter((x) => x !== e.id)
                            : [...prev.assigneeEmployeeIds, e.id];
                          return {
                            ...prev,
                            assigneeEmployeeIds: next,
                            taskLeadEmployeeId:
                              prev.taskLeadEmployeeId && next.includes(prev.taskLeadEmployeeId)
                                ? prev.taskLeadEmployeeId
                                : null,
                          };
                        })
                      }
                      className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                        selected
                          ? 'border-brand-600 bg-brand-50 text-brand-700'
                          : 'border-slate-200 text-slate-700'
                      }`}
                    >
                      {e.firstName} {e.lastName}
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-slate-700">Description</label>
            <textarea
              maxLength={4000}
              rows={2}
              value={form.description ?? ''}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="flex justify-end gap-2 border-t border-slate-100 pt-4">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createMutation.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              {createMutation.isPending && <Loader2 className="h-4 w-4 animate-spin" />}
              Create Task
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, FolderKanban, Loader2, Plus, Search } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import {
  PROJECT_STATUSES,
  type CreateProjectRequest,
  type ProjectStatus,
  type ProjectView,
} from '@/types/work';
import type { DepartmentView } from '@/types/hr';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

export function ProjectsPage() {
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canCreate = hasPermission('PROJECT_CREATE');
  const canViewDepartments = hasPermission('DEPARTMENT_VIEW');

  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);

  const today = new Date().toISOString().slice(0, 10);
  const [form, setForm] = useState<CreateProjectRequest>({
    name: '',
    code: '',
    description: '',
    objectives: '',
    ownerDepartmentId: 0,
    participatingDepartmentIds: [],
    startDate: today,
    expectedEndDate: today,
    actualCompletionDate: null,
    status: 'PLANNED',
  });
  const [formError, setFormError] = useState<{ message: string; details?: string[] } | null>(null);

  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (search) params.set('search', search);
  if (statusFilter) params.set('status', statusFilter);
  if (departmentFilter) params.set('departmentId', departmentFilter);

  const projectsQuery = useQuery({
    queryKey: ['projects', { page, search, statusFilter, departmentFilter }],
    queryFn: () => apiClient.get<PageResponse<ProjectView>>(`/api/v1/projects?${params}`),
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments', 'all-active'],
    queryFn: () =>
      apiClient.get<PageResponse<DepartmentView>>('/api/v1/departments?active=true&page=0&size=100'),
    enabled: canViewDepartments,
  });

  const createMutation = useMutation({
    mutationFn: (payload: CreateProjectRequest) =>
      apiClient.post<ProjectView>('/api/v1/projects', payload),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      pushToast({
        variant: 'success',
        title: 'Project created',
        message: `${created.name} (${created.code})`,
      });
      setCreateOpen(false);
      setFormError(null);
    },
    onError: (err) => {
      if (err instanceof ApiError) {
        setFormError({ message: err.message, details: err.details });
      } else {
        setFormError({ message: 'Failed to create project.' });
      }
    },
  });

  const toggleDepartment = (id: number) => {
    setForm((prev) => ({
      ...prev,
      participatingDepartmentIds: prev.participatingDepartmentIds.includes(id)
        ? prev.participatingDepartmentIds.filter((d) => d !== id)
        : [...prev.participatingDepartmentIds, id],
    }));
  };

  const handleCreateSubmit = (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!form.ownerDepartmentId) {
      setFormError({ message: 'Please select an owning department.' });
      return;
    }
    // Backend requires ownerDepartmentId to be included in participatingDepartmentIds
    const participating = Array.from(
      new Set([form.ownerDepartmentId, ...form.participatingDepartmentIds]),
    );
    createMutation.mutate({
      ...form,
      description: form.description?.trim() || undefined,
      objectives: form.objectives?.trim() || undefined,
      participatingDepartmentIds: participating,
      actualCompletionDate: form.status === 'COMPLETED' ? form.actualCompletionDate || today : null,
    });
  };

  const departments = departmentsQuery.data?.content ?? [];
  const data = projectsQuery.data;
  const rows = data?.content ?? [];

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Projects</h1>
          <p className="mt-1 text-sm text-slate-600">
            Active projects within your authorized department scope.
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
            New Project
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
          className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4"
        >
          <div className="relative">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search name or code"
              className="w-full rounded-lg border border-slate-300 py-2 pr-3 pl-9 text-sm focus:border-brand-500 focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            aria-label="Filter by project status"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">All statuses</option>
            {PROJECT_STATUSES.map((s) => (
              <option key={s} value={s}>
                {s.replace(/_/g, ' ')}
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
              <option value="">All departments</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name} ({d.code})
                </option>
              ))}
            </select>
          )}
          <button
            type="submit"
            className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
          >
            Apply filters
          </button>
        </form>
      </div>

      {/* Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {projectsQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : projectsQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {projectsQuery.error instanceof ApiError
              ? projectsQuery.error.message
              : 'Failed to load projects.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <FolderKanban className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No projects found</p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-3">Code</th>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Owner Dept</th>
                    <th className="px-4 py-3">Departments</th>
                    <th className="px-4 py-3">Timeline</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((p) => (
                    <tr key={p.id} className="transition hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs text-slate-700">{p.code}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{p.name}</td>
                      <td className="px-4 py-3 text-slate-600">{p.ownerDepartmentName}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {p.participatingDepartments.length} participating
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {p.startDate} → {p.expectedEndDate}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={p.status} />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/projects/${p.id}`}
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

      {/* Create Project Modal */}
      <Modal
        open={createOpen}
        title="Create Project"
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
              <label className="block text-xs font-medium text-slate-700">Project Code *</label>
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
              <label className="block text-xs font-medium text-slate-700">Status *</label>
              <select
                value={form.status}
                onChange={(e) => setForm({ ...form, status: e.target.value as ProjectStatus })}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                {PROJECT_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s.replace(/_/g, ' ')}
                  </option>
                ))}
              </select>
            </div>
            <div className="sm:col-span-2">
              <label className="block text-xs font-medium text-slate-700">Project Name *</label>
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
              <label className="block text-xs font-medium text-slate-700">Start Date *</label>
              <input
                type="date"
                required
                value={form.startDate}
                onChange={(e) => setForm({ ...form, startDate: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Expected End Date *</label>
              <input
                type="date"
                required
                value={form.expectedEndDate}
                onChange={(e) => setForm({ ...form, expectedEndDate: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            {form.status === 'COMPLETED' && (
              <div>
                <label className="block text-xs font-medium text-slate-700">
                  Actual Completion Date *
                </label>
                <input
                  type="date"
                  required
                  value={form.actualCompletionDate ?? ''}
                  onChange={(e) =>
                    setForm({ ...form, actualCompletionDate: e.target.value || null })
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            )}
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">
              Additional Participating Departments
            </label>
            <div className="mt-1.5 flex max-h-32 flex-wrap gap-2 overflow-y-auto rounded-lg border border-slate-200 p-2.5">
              {departments
                .filter((d) => d.id !== form.ownerDepartmentId)
                .map((d) => {
                  const selected = form.participatingDepartmentIds.includes(d.id);
                  return (
                    <button
                      key={d.id}
                      type="button"
                      onClick={() => toggleDepartment(d.id)}
                      className={`rounded-full border px-2.5 py-1 text-xs font-medium transition ${
                        selected
                          ? 'border-brand-600 bg-brand-50 text-brand-700'
                          : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                      }`}
                    >
                      {d.name}
                    </button>
                  );
                })}
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Description</label>
            <textarea
              maxLength={2000}
              rows={2}
              value={form.description ?? ''}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Objectives</label>
            <textarea
              maxLength={4000}
              rows={2}
              value={form.objectives ?? ''}
              onChange={(e) => setForm({ ...form, objectives: e.target.value })}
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
              Create Project
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

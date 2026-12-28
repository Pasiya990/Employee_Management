import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Building2, Eye, Loader2, Plus } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import { Modal } from '@/components/ui/Modal';
import type { DepartmentRequest, DepartmentView, OrganizationView } from '@/types/hr';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

export function DepartmentsPage() {
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canCreate = hasPermission('DEPARTMENT_CREATE');
  const canViewOrg = hasPermission('ORGANIZATION_VIEW');

  const [activeFilter, setActiveFilter] = useState<'all' | 'true' | 'false'>('all');
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState<DepartmentRequest>({
    organizationId: 0,
    name: '',
    code: '',
    description: '',
  });
  const [formError, setFormError] = useState<{ message: string; details?: string[] } | null>(null);

  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (activeFilter !== 'all') params.set('active', activeFilter);

  const departmentsQuery = useQuery({
    queryKey: ['departments', { page, activeFilter }],
    queryFn: () => apiClient.get<PageResponse<DepartmentView>>(`/api/v1/departments?${params}`),
  });

  const orgQuery = useQuery({
    queryKey: ['organization'],
    queryFn: () => apiClient.get<OrganizationView>('/api/v1/organization'),
    enabled: canViewOrg,
  });

  const createMutation = useMutation({
    mutationFn: (payload: DepartmentRequest) =>
      apiClient.post<DepartmentView>('/api/v1/departments', payload),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['departments'] });
      pushToast({
        variant: 'success',
        title: 'Department created',
        message: `${created.name} (${created.code})`,
      });
      setCreateOpen(false);
      setFormError(null);
    },
    onError: (err) => {
      if (err instanceof ApiError) {
        setFormError({ message: err.message, details: err.details });
      } else {
        setFormError({ message: 'Failed to create department.' });
      }
    },
  });

  const handleOpenCreate = () => {
    setFormError(null);
    setForm({
      organizationId: orgQuery.data?.id ?? 0,
      name: '',
      code: '',
      description: '',
    });
    setCreateOpen(true);
  };

  const handleCreateSubmit = (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!form.organizationId) {
      setFormError({ message: 'Organization ID is required.' });
      return;
    }
    createMutation.mutate({
      ...form,
      description: form.description?.trim() || undefined,
    });
  };

  const data = departmentsQuery.data;
  const rows = data?.content ?? [];

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Departments</h1>
          <p className="mt-1 text-sm text-slate-600">
            {orgQuery.data
              ? `${orgQuery.data.name} (${orgQuery.data.code})`
              : 'Organizational departments within your authorized scope.'}
          </p>
        </div>
        {canCreate && (
          <button
            type="button"
            onClick={handleOpenCreate}
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700"
          >
            <Plus className="h-4 w-4" />
            New Department
          </button>
        )}
      </div>

      {/* Filter bar (backend supports active, page, size) */}
      <div className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <label htmlFor="dept-status-filter" className="text-xs font-medium text-slate-600">
          Status
        </label>
        <select
          id="dept-status-filter"
          value={activeFilter}
          onChange={(e) => {
            setActiveFilter(e.target.value as 'all' | 'true' | 'false');
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-brand-500 focus:outline-none"
        >
          <option value="all">All departments</option>
          <option value="true">Active only</option>
          <option value="false">Inactive only</option>
        </select>
      </div>

      {/* Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {departmentsQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : departmentsQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {departmentsQuery.error instanceof ApiError
              ? departmentsQuery.error.message
              : 'Failed to load departments.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <Building2 className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No departments found</p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-3">Code</th>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Description</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((dept) => (
                    <tr key={dept.id} className="transition hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs text-slate-700">{dept.code}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{dept.name}</td>
                      <td className="max-w-xs truncate px-4 py-3 text-slate-600">
                        {dept.description ?? '—'}
                      </td>
                      <td className="px-4 py-3">
                        <span
                          className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                            dept.active
                              ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                              : 'border-slate-200 bg-slate-100 text-slate-600'
                          }`}
                        >
                          {dept.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/departments/${dept.id}`}
                          className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 transition hover:bg-slate-100"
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

      {/* Create Department Modal */}
      <Modal open={createOpen} title="Create Department" onClose={() => setCreateOpen(false)}>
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

          {!orgQuery.data && (
            <div>
              <label className="block text-xs font-medium text-slate-700">Organization ID *</label>
              <input
                type="number"
                required
                min={1}
                value={form.organizationId || ''}
                onChange={(e) => setForm({ ...form, organizationId: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-slate-700">Department Name *</label>
            <input
              type="text"
              required
              maxLength={150}
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Code *</label>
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
            <label className="block text-xs font-medium text-slate-700">Description</label>
            <textarea
              maxLength={500}
              rows={3}
              value={form.description ?? ''}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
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
              Create
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

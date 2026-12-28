import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, Search, Loader2, Users, Eye } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import {
  EMPLOYMENT_STATUSES,
  type CreateEmployeeRequest,
  type DepartmentView,
  type EmployeeView,
  type EmploymentStatus,
} from '@/types/hr';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

export function EmployeesPage() {
  const { user, hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const isSystemAdmin = user?.roles.includes('SYSTEM_ADMIN') ?? false;
  const canCreate = isSystemAdmin && hasPermission('EMPLOYEE_CREATE');
  const canViewDepartments = hasPermission('DEPARTMENT_VIEW');

  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [departmentFilter, setDepartmentFilter] = useState<string>('');
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);

  const [form, setForm] = useState<CreateEmployeeRequest>({
    employeeNumber: '',
    firstName: '',
    lastName: '',
    email: '',
    phone: '',
    jobTitle: '',
    employmentStatus: 'ACTIVE',
    dateJoined: new Date().toISOString().slice(0, 10),
    dateLeft: null,
    departmentId: 0,
  });
  const [formError, setFormError] = useState<{ message: string; details?: string[] } | null>(null);

  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (search) params.set('search', search);
  if (statusFilter) params.set('status', statusFilter);
  if (departmentFilter) params.set('departmentId', departmentFilter);

  const employeesQuery = useQuery({
    queryKey: ['employees', { page, search, statusFilter, departmentFilter }],
    queryFn: () => apiClient.get<PageResponse<EmployeeView>>(`/api/v1/employees?${params}`),
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments', 'all-active'],
    queryFn: () =>
      apiClient.get<PageResponse<DepartmentView>>('/api/v1/departments?active=true&page=0&size=100'),
    enabled: canViewDepartments,
  });

  const createMutation = useMutation({
    mutationFn: (payload: CreateEmployeeRequest) =>
      apiClient.post<EmployeeView>('/api/v1/employees', payload),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['employees'] });
      pushToast({
        variant: 'success',
        title: 'Employee created',
        message: `${created.firstName} ${created.lastName} (${created.employeeNumber})`,
      });
      setCreateOpen(false);
      setFormError(null);
    },
    onError: (err) => {
      if (err instanceof ApiError) {
        setFormError({ message: err.message, details: err.details });
      } else {
        setFormError({ message: 'Failed to create employee.' });
      }
    },
  });

  const handleSearchSubmit = (e: FormEvent) => {
    e.preventDefault();
    setPage(0);
    setSearch(searchInput.trim());
  };

  const handleCreateSubmit = (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!form.departmentId) {
      setFormError({ message: 'Please select a department.' });
      return;
    }
    createMutation.mutate({
      ...form,
      phone: form.phone?.trim() || undefined,
      jobTitle: form.jobTitle?.trim() || undefined,
      dateLeft: form.dateLeft || null,
    });
  };

  const departments = departmentsQuery.data?.content ?? [];
  const data = employeesQuery.data;
  const rows = data?.content ?? [];

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Employees</h1>
          <p className="mt-1 text-sm text-slate-600">
            Directory of employees within your authorized scope.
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
            New Employee
          </button>
        )}
      </div>

      {/* Filters */}
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <form onSubmit={handleSearchSubmit} className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <div className="relative">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search name or employee #"
              className="w-full rounded-lg border border-slate-300 py-2 pr-3 pl-9 text-sm focus:border-brand-500 focus:ring-2 focus:ring-brand-500/20 focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            aria-label="Filter by employment status"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:ring-2 focus:ring-brand-500/20 focus:outline-none"
          >
            <option value="">All statuses</option>
            {EMPLOYMENT_STATUSES.map((s) => (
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
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:ring-2 focus:ring-brand-500/20 focus:outline-none"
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
            className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-100"
          >
            Apply filters
          </button>
        </form>
      </div>

      {/* Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {employeesQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : employeesQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {employeesQuery.error instanceof ApiError
              ? employeesQuery.error.message
              : 'Failed to load employees.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <Users className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No employees found</p>
            <p className="mt-1 text-xs text-slate-500">
              Try adjusting your search or filter criteria.
            </p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-3">Employee #</th>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Email</th>
                    <th className="px-4 py-3">Job Title</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((emp) => (
                    <tr key={emp.id} className="transition hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs text-slate-700">
                        {emp.employeeNumber}
                      </td>
                      <td className="px-4 py-3 font-medium text-slate-900">
                        {emp.firstName} {emp.lastName}
                      </td>
                      <td className="px-4 py-3 text-slate-600">{emp.email}</td>
                      <td className="px-4 py-3 text-slate-600">{emp.jobTitle ?? '—'}</td>
                      <td className="px-4 py-3">
                        <StatusBadge status={emp.employmentStatus} />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/employees/${emp.id}`}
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

      {/* Create Employee Modal */}
      <Modal
        open={createOpen}
        title="Create Employee"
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
              <label className="block text-xs font-medium text-slate-700">Employee Number *</label>
              <input
                type="text"
                required
                maxLength={50}
                value={form.employeeNumber}
                onChange={(e) => setForm({ ...form, employeeNumber: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Department *</label>
              <select
                required
                value={form.departmentId || ''}
                onChange={(e) => setForm({ ...form, departmentId: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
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
              <label className="block text-xs font-medium text-slate-700">First Name *</label>
              <input
                type="text"
                required
                maxLength={100}
                value={form.firstName}
                onChange={(e) => setForm({ ...form, firstName: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Last Name *</label>
              <input
                type="text"
                required
                maxLength={100}
                value={form.lastName}
                onChange={(e) => setForm({ ...form, lastName: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Email *</label>
              <input
                type="email"
                required
                maxLength={255}
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Phone</label>
              <input
                type="text"
                maxLength={30}
                value={form.phone ?? ''}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Job Title</label>
              <input
                type="text"
                maxLength={150}
                value={form.jobTitle ?? ''}
                onChange={(e) => setForm({ ...form, jobTitle: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Status *</label>
              <select
                required
                value={form.employmentStatus}
                onChange={(e) =>
                  setForm({ ...form, employmentStatus: e.target.value as EmploymentStatus })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              >
                {EMPLOYMENT_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s.replace(/_/g, ' ')}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Date Joined *</label>
              <input
                type="date"
                required
                value={form.dateJoined}
                onChange={(e) => setForm({ ...form, dateJoined: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Date Left</label>
              <input
                type="date"
                value={form.dateLeft ?? ''}
                onChange={(e) => setForm({ ...form, dateLeft: e.target.value || null })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-2.5 border-t border-slate-100 pt-4">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createMutation.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              {createMutation.isPending && <Loader2 className="h-4 w-4 animate-spin" />}
              Create Employee
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

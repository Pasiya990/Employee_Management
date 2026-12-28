import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Loader2, Pencil, Power } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Pagination } from '@/components/ui/Pagination';
import type { DepartmentRequest, DepartmentView, EmployeeView } from '@/types/hr';
import type { PageResponse } from '@/types/api';

export function DepartmentDetailPage() {
  const { id } = useParams<{ id: string }>();
  const departmentId = Number(id);
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canUpdate =
    hasPermission('DEPARTMENT_UPDATE') || hasPermission('DEPARTMENT_MANAGE');
  const canDeactivate = hasPermission('DEPARTMENT_DEACTIVATE');
  const canViewEmployees = hasPermission('EMPLOYEE_VIEW');

  const [editOpen, setEditOpen] = useState(false);
  const [confirmStatusOpen, setConfirmStatusOpen] = useState(false);
  const [empPage, setEmpPage] = useState(0);
  const [editForm, setEditForm] = useState<DepartmentRequest | null>(null);

  const deptQuery = useQuery({
    queryKey: ['departments', departmentId],
    queryFn: () => apiClient.get<DepartmentView>(`/api/v1/departments/${departmentId}`),
    enabled: Number.isFinite(departmentId) && departmentId > 0,
  });

  const employeesQuery = useQuery({
    queryKey: ['employees', { departmentFilter: String(departmentId), page: empPage }],
    queryFn: () =>
      apiClient.get<PageResponse<EmployeeView>>(
        `/api/v1/employees?departmentId=${departmentId}&page=${empPage}&size=10`,
      ),
    enabled: canViewEmployees && Number.isFinite(departmentId) && departmentId > 0,
  });

  const updateMutation = useMutation({
    mutationFn: (payload: DepartmentRequest) =>
      apiClient.put<DepartmentView>(`/api/v1/departments/${departmentId}`, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['departments'] });
      pushToast({ variant: 'success', title: 'Department updated' });
      setEditOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Update failed',
        message: err instanceof ApiError ? err.message : 'Unable to update department.',
      });
    },
  });

  const statusMutation = useMutation({
    mutationFn: (active: boolean) =>
      apiClient.patch<DepartmentView>(`/api/v1/departments/${departmentId}/status`, { active }),
    onSuccess: (updated) => {
      queryClient.invalidateQueries({ queryKey: ['departments'] });
      pushToast({
        variant: 'success',
        title: updated.active ? 'Department activated' : 'Department deactivated',
      });
      setConfirmStatusOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Status change failed',
        message: err instanceof ApiError ? err.message : 'Unable to change status.',
      });
    },
  });

  if (deptQuery.isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      </div>
    );
  }

  if (deptQuery.isError || !deptQuery.data) {
    return (
      <div className="mx-auto max-w-3xl rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-red-600">
          {deptQuery.error instanceof ApiError ? deptQuery.error.message : 'Department not found.'}
        </p>
        <Link to="/departments" className="mt-4 inline-block text-sm font-medium text-brand-600">
          Back to departments
        </Link>
      </div>
    );
  }

  const dept = deptQuery.data;

  const openEdit = () => {
    setEditForm({
      organizationId: dept.organizationId,
      name: dept.name,
      code: dept.code,
      description: dept.description ?? '',
    });
    setEditOpen(true);
  };

  const handleEditSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!editForm) return;
    updateMutation.mutate({
      ...editForm,
      description: editForm.description?.trim() || undefined,
    });
  };

  const empData = employeesQuery.data;
  const empRows = empData?.content ?? [];

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            to="/departments"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to departments
          </Link>
          <div className="mt-2 flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">{dept.name}</h1>
            <span
              className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                dept.active
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                  : 'border-slate-200 bg-slate-100 text-slate-600'
              }`}
            >
              {dept.active ? 'Active' : 'Inactive'}
            </span>
          </div>
          <p className="mt-0.5 font-mono text-xs text-slate-500">Code: {dept.code}</p>
        </div>

        <div className="flex gap-2">
          {canUpdate && (
            <button
              type="button"
              onClick={openEdit}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              <Pencil className="h-3.5 w-3.5" />
              Edit
            </button>
          )}
          {canDeactivate && (
            <button
              type="button"
              onClick={() => setConfirmStatusOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              <Power className="h-3.5 w-3.5" />
              {dept.active ? 'Deactivate' : 'Activate'}
            </button>
          )}
        </div>
      </div>

      {/* Info */}
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="text-sm font-semibold text-slate-900">Description</h2>
        <p className="mt-2 text-sm text-slate-600">
          {dept.description ?? 'No description provided.'}
        </p>
      </section>

      {/* Employees in department */}
      {canViewEmployees && (
        <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
          <div className="border-b border-slate-200 px-6 py-4">
            <h2 className="text-base font-semibold text-slate-900">Department Employees</h2>
          </div>
          {employeesQuery.isLoading ? (
            <div className="flex items-center justify-center py-12">
              <Loader2 className="h-5 w-5 animate-spin text-slate-400" />
            </div>
          ) : empRows.length === 0 ? (
            <p className="py-10 text-center text-sm text-slate-500">
              No employees found in this department.
            </p>
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                    <tr>
                      <th className="px-4 py-3">Employee #</th>
                      <th className="px-4 py-3">Name</th>
                      <th className="px-4 py-3">Job Title</th>
                      <th className="px-4 py-3">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {empRows.map((e) => (
                      <tr key={e.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 font-mono text-xs text-slate-700">
                          {e.employeeNumber}
                        </td>
                        <td className="px-4 py-3 font-medium text-brand-700">
                          <Link to={`/employees/${e.id}`} className="hover:underline">
                            {e.firstName} {e.lastName}
                          </Link>
                        </td>
                        <td className="px-4 py-3 text-slate-600">{e.jobTitle ?? '—'}</td>
                        <td className="px-4 py-3">
                          <StatusBadge status={e.employmentStatus} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {empData && (
                <Pagination
                  page={empData.number}
                  totalPages={empData.totalPages}
                  totalElements={empData.totalElements}
                  size={empData.size}
                  onPageChange={setEmpPage}
                />
              )}
            </>
          )}
        </section>
      )}

      {/* Edit Modal */}
      <Modal open={editOpen} title="Edit Department" onClose={() => setEditOpen(false)}>
        {editForm && (
          <form onSubmit={handleEditSubmit} className="space-y-4">
            <div>
              <label className="block text-xs font-medium text-slate-700">Name *</label>
              <input
                type="text"
                required
                maxLength={150}
                value={editForm.name}
                onChange={(e) => setEditForm({ ...editForm, name: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Code *</label>
              <input
                type="text"
                required
                maxLength={50}
                value={editForm.code}
                onChange={(e) => setEditForm({ ...editForm, code: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Description</label>
              <textarea
                maxLength={500}
                rows={3}
                value={editForm.description ?? ''}
                onChange={(e) => setEditForm({ ...editForm, description: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setEditOpen(false)}
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={updateMutation.isPending}
                className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
              >
                Save Changes
              </button>
            </div>
          </form>
        )}
      </Modal>

      <ConfirmDialog
        open={confirmStatusOpen}
        title={dept.active ? 'Deactivate Department' : 'Activate Department'}
        message={`Are you sure you want to ${dept.active ? 'deactivate' : 'activate'} ${dept.name}?`}
        confirmLabel={dept.active ? 'Deactivate' : 'Activate'}
        destructive={dept.active}
        loading={statusMutation.isPending}
        onCancel={() => setConfirmStatusOpen(false)}
        onConfirm={() => statusMutation.mutate(!dept.active)}
      />
    </div>
  );
}

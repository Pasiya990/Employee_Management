import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ArrowRightLeft, Loader2, Pencil, Shield } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import {
  EMPLOYMENT_STATUSES,
  type AssignRoleRequest,
  type DepartmentTransferRequest,
  type DepartmentView,
  type EmployeeView,
  type EmploymentStatus,
  type MembershipHistoryView,
  type RoleAssignmentView,
  type RoleView,
  type UpdateEmployeeRequest,
} from '@/types/hr';
import type { PageResponse } from '@/types/api';

export function EmployeeDetailPage() {
  const { id } = useParams<{ id: string }>();
  const employeeId = Number(id);
  const { user, hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const isSystemAdmin = user?.roles.includes('SYSTEM_ADMIN') ?? false;
  const canUpdate = isSystemAdmin && hasPermission('EMPLOYEE_UPDATE');
  const canDeactivate = isSystemAdmin && hasPermission('EMPLOYEE_DEACTIVATE');
  const canViewRoles = hasPermission('ROLE_VIEW');
  const canAssignRoles = isSystemAdmin && hasPermission('ROLE_ASSIGN');
  const canRevokeRoles = isSystemAdmin && hasPermission('ROLE_REVOKE');
  const canViewDepartments = hasPermission('DEPARTMENT_VIEW');

  const [editOpen, setEditOpen] = useState(false);
  const [transferOpen, setTransferOpen] = useState(false);
  const [assignRoleOpen, setAssignRoleOpen] = useState(false);
  const [pendingRevoke, setPendingRevoke] = useState<RoleAssignmentView | null>(null);

  const [editForm, setEditForm] = useState<UpdateEmployeeRequest | null>(null);
  const [transferForm, setTransferForm] = useState<DepartmentTransferRequest>({
    new_department_id: 0,
    transfer_date: new Date().toISOString().slice(0, 10),
    reason: '',
  });
  const [roleForm, setRoleForm] = useState<AssignRoleRequest>({
    roleId: 0,
    departmentId: null,
    startDate: new Date().toISOString().slice(0, 10),
  });
  const [statusChoice, setStatusChoice] = useState<EmploymentStatus>('ACTIVE');

  const employeeQuery = useQuery({
    queryKey: ['employees', employeeId],
    queryFn: () => apiClient.get<EmployeeView>(`/api/v1/employees/${employeeId}`),
    enabled: Number.isFinite(employeeId) && employeeId > 0,
  });

  const historyQuery = useQuery({
    queryKey: ['employees', employeeId, 'department-history'],
    queryFn: () =>
      apiClient.get<MembershipHistoryView[]>(`/api/v1/employees/${employeeId}/department-history`),
    enabled: Number.isFinite(employeeId) && employeeId > 0,
  });

  const roleHistoryQuery = useQuery({
    queryKey: ['employees', employeeId, 'roles'],
    queryFn: () => apiClient.get<RoleAssignmentView[]>(`/api/v1/employees/${employeeId}/roles`),
    enabled: canViewRoles && Number.isFinite(employeeId) && employeeId > 0,
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments', 'all-active'],
    queryFn: () =>
      apiClient.get<PageResponse<DepartmentView>>('/api/v1/departments?active=true&page=0&size=100'),
    enabled: canViewDepartments && (transferOpen || assignRoleOpen),
  });

  const rolesCatalogQuery = useQuery({
    queryKey: ['roles'],
    queryFn: () => apiClient.get<RoleView[]>('/api/v1/roles'),
    enabled: canAssignRoles && assignRoleOpen,
  });

  const updateMutation = useMutation({
    mutationFn: (payload: UpdateEmployeeRequest) =>
      apiClient.put<EmployeeView>(`/api/v1/employees/${employeeId}`, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['employees'] });
      pushToast({ variant: 'success', title: 'Employee updated' });
      setEditOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Update failed',
        message: err instanceof ApiError ? err.message : 'Unable to update employee.',
      });
    },
  });

  const statusMutation = useMutation({
    mutationFn: (status: EmploymentStatus) =>
      apiClient.patch<EmployeeView>(`/api/v1/employees/${employeeId}/status`, { status }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['employees'] });
      pushToast({ variant: 'success', title: 'Employment status updated' });
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Status change failed',
        message: err instanceof ApiError ? err.message : 'Unable to update status.',
      });
    },
  });

  const transferMutation = useMutation({
    mutationFn: (payload: DepartmentTransferRequest) =>
      apiClient.post(`/api/v1/employees/${employeeId}/department-transfer`, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['employees', employeeId] });
      pushToast({ variant: 'success', title: 'Employee transferred' });
      setTransferOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Transfer failed',
        message: err instanceof ApiError ? err.message : 'Unable to transfer employee.',
      });
    },
  });

  const assignRoleMutation = useMutation({
    mutationFn: (payload: AssignRoleRequest) =>
      apiClient.post<RoleAssignmentView>(`/api/v1/employees/${employeeId}/roles`, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['employees', employeeId, 'roles'] });
      pushToast({ variant: 'success', title: 'Role assigned' });
      setAssignRoleOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Role assignment failed',
        message: err instanceof ApiError ? err.message : 'Unable to assign role.',
      });
    },
  });

  const revokeRoleMutation = useMutation({
    mutationFn: (assignmentId: number) =>
      apiClient.delete<RoleAssignmentView>(
        `/api/v1/employees/${employeeId}/roles/${assignmentId}`,
      ),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['employees', employeeId, 'roles'] });
      pushToast({ variant: 'success', title: 'Role revoked' });
      setPendingRevoke(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Revoke failed',
        message: err instanceof ApiError ? err.message : 'Unable to revoke role.',
      });
    },
  });

  if (employeeQuery.isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      </div>
    );
  }

  if (employeeQuery.isError || !employeeQuery.data) {
    return (
      <div className="mx-auto max-w-3xl rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-red-600">
          {employeeQuery.error instanceof ApiError
            ? employeeQuery.error.message
            : 'Employee not found.'}
        </p>
        <Link to="/employees" className="mt-4 inline-block text-sm font-medium text-brand-600">
          Back to employees
        </Link>
      </div>
    );
  }

  const emp = employeeQuery.data;
  const openEdit = () => {
    setEditForm({
      employeeNumber: emp.employeeNumber,
      firstName: emp.firstName,
      lastName: emp.lastName,
      email: emp.email,
      phone: emp.phone ?? '',
      jobTitle: emp.jobTitle ?? '',
      employmentStatus: emp.employmentStatus,
      dateJoined: emp.dateJoined,
      dateLeft: emp.dateLeft,
    });
    setEditOpen(true);
  };

  const handleEditSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!editForm) return;
    updateMutation.mutate({
      ...editForm,
      phone: editForm.phone?.trim() || undefined,
      jobTitle: editForm.jobTitle?.trim() || undefined,
      dateLeft: editForm.dateLeft || null,
    });
  };

  const departments = departmentsQuery.data?.content ?? [];
  const rolesCatalog = (rolesCatalogQuery.data ?? []).filter((r) => r.active);
  const currentMembership = (historyQuery.data ?? []).find((h) => h.current);

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            to="/employees"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to employees
          </Link>
          <div className="mt-2 flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              {emp.firstName} {emp.lastName}
            </h1>
            <StatusBadge status={emp.employmentStatus} />
          </div>
          <p className="mt-0.5 text-sm text-slate-600">
            {emp.jobTitle ?? 'Team Member'} · {emp.employeeNumber}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          {canUpdate && (
            <>
              <button
                type="button"
                onClick={openEdit}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <Pencil className="h-3.5 w-3.5" />
                Edit
              </button>
              <button
                type="button"
                onClick={() => setTransferOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <ArrowRightLeft className="h-3.5 w-3.5" />
                Transfer
              </button>
            </>
          )}
        </div>
      </div>

      {/* Profile info */}
      <section className="grid gap-4 rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:grid-cols-2 lg:grid-cols-3">
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Email</p>
          <p className="mt-1 text-sm text-slate-900">{emp.email}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Phone</p>
          <p className="mt-1 text-sm text-slate-900">{emp.phone ?? '—'}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Current Department</p>
          <p className="mt-1 text-sm text-slate-900">
            {currentMembership
              ? `${currentMembership.departmentName} (${currentMembership.departmentCode})`
              : '—'}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Date Joined</p>
          <p className="mt-1 text-sm text-slate-900">{emp.dateJoined}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Date Left</p>
          <p className="mt-1 text-sm text-slate-900">{emp.dateLeft ?? '—'}</p>
        </div>
        {canDeactivate && (
          <div>
            <p className="text-xs font-medium text-slate-500 uppercase">Change Status</p>
            <div className="mt-1 flex gap-2">
              <select
                value={statusChoice}
                onChange={(e) => setStatusChoice(e.target.value as EmploymentStatus)}
                className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs"
              >
                {EMPLOYMENT_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s.replace(/_/g, ' ')}
                  </option>
                ))}
              </select>
              <button
                type="button"
                disabled={statusMutation.isPending}
                onClick={() => statusMutation.mutate(statusChoice)}
                className="rounded-lg bg-slate-900 px-3 py-1 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-60"
              >
                Apply
              </button>
            </div>
          </div>
        )}
      </section>

      {/* Department history */}
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="text-base font-semibold text-slate-900">Department Membership History</h2>
        {historyQuery.isLoading ? (
          <Loader2 className="mt-4 h-5 w-5 animate-spin text-slate-400" />
        ) : (historyQuery.data ?? []).length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">No membership records found.</p>
        ) : (
          <ul className="mt-4 divide-y divide-slate-100">
            {(historyQuery.data ?? []).map((item, idx) => (
              <li key={`${item.departmentCode}-${item.startDate}-${idx}`} className="flex items-center justify-between py-3 text-sm">
                <div>
                  <p className="font-medium text-slate-900">
                    {item.departmentName}{' '}
                    <span className="font-mono text-xs text-slate-500">({item.departmentCode})</span>
                  </p>
                  <p className="text-xs text-slate-500">
                    {item.startDate} → {item.endDate ?? 'Present'}
                  </p>
                </div>
                {item.current && (
                  <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
                    Current
                  </span>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      {/* Roles */}
      {canViewRoles && (
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Shield className="h-4.5 w-4.5 text-slate-500" />
              <h2 className="text-base font-semibold text-slate-900">Role Assignments</h2>
            </div>
            {canAssignRoles && (
              <button
                type="button"
                onClick={() => setAssignRoleOpen(true)}
                className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                Assign Role
              </button>
            )}
          </div>
          {roleHistoryQuery.isLoading ? (
            <Loader2 className="mt-4 h-5 w-5 animate-spin text-slate-400" />
          ) : (roleHistoryQuery.data ?? []).length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No role assignments recorded.</p>
          ) : (
            <ul className="mt-4 divide-y divide-slate-100">
              {(roleHistoryQuery.data ?? []).map((r) => (
                <li key={r.id} className="flex flex-wrap items-center justify-between gap-2 py-3 text-sm">
                  <div>
                    <p className="font-medium text-slate-900">
                      {r.roleName}{' '}
                      <span className="font-mono text-xs text-slate-500">({r.roleCode})</span>
                    </p>
                    <p className="text-xs text-slate-500">
                      Scope: {r.departmentName ?? 'Organization-wide'} · From {r.startDate}
                      {r.endDate ? ` to ${r.endDate}` : ''}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                        r.active ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-600'
                      }`}
                    >
                      {r.active ? 'Active' : 'Inactive'}
                    </span>
                    {canRevokeRoles && r.active && (
                      <button
                        type="button"
                        onClick={() => setPendingRevoke(r)}
                        className="rounded-md border border-red-200 px-2 py-0.5 text-xs font-medium text-red-700 hover:bg-red-50"
                      >
                        Revoke
                      </button>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}

      {/* Edit Modal */}
      <Modal open={editOpen} title="Edit Employee" onClose={() => setEditOpen(false)} maxWidth="max-w-xl">
        {editForm && (
          <form onSubmit={handleEditSubmit} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-medium text-slate-700">Employee Number *</label>
                <input
                  type="text"
                  required
                  value={editForm.employeeNumber}
                  onChange={(e) => setEditForm({ ...editForm, employeeNumber: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Email *</label>
                <input
                  type="email"
                  required
                  value={editForm.email}
                  onChange={(e) => setEditForm({ ...editForm, email: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">First Name *</label>
                <input
                  type="text"
                  required
                  value={editForm.firstName}
                  onChange={(e) => setEditForm({ ...editForm, firstName: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Last Name *</label>
                <input
                  type="text"
                  required
                  value={editForm.lastName}
                  onChange={(e) => setEditForm({ ...editForm, lastName: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Phone</label>
                <input
                  type="text"
                  value={editForm.phone ?? ''}
                  onChange={(e) => setEditForm({ ...editForm, phone: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Job Title</label>
                <input
                  type="text"
                  value={editForm.jobTitle ?? ''}
                  onChange={(e) => setEditForm({ ...editForm, jobTitle: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <div className="flex justify-end gap-2 pt-2">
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

      {/* Transfer Modal */}
      <Modal open={transferOpen} title="Transfer Department" onClose={() => setTransferOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            transferMutation.mutate({
              ...transferForm,
              reason: transferForm.reason?.trim() || undefined,
            });
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">New Department *</label>
            <select
              required
              value={transferForm.new_department_id || ''}
              onChange={(e) =>
                setTransferForm({ ...transferForm, new_department_id: Number(e.target.value) })
              }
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
            <label className="block text-xs font-medium text-slate-700">Transfer Date *</label>
            <input
              type="date"
              required
              value={transferForm.transfer_date}
              onChange={(e) => setTransferForm({ ...transferForm, transfer_date: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Reason</label>
            <textarea
              maxLength={500}
              rows={3}
              value={transferForm.reason ?? ''}
              onChange={(e) => setTransferForm({ ...transferForm, reason: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setTransferOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={transferMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              Transfer
            </button>
          </div>
        </form>
      </Modal>

      {/* Assign Role Modal */}
      <Modal open={assignRoleOpen} title="Assign Role" onClose={() => setAssignRoleOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            assignRoleMutation.mutate(roleForm);
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Role *</label>
            <select
              required
              value={roleForm.roleId || ''}
              onChange={(e) => setRoleForm({ ...roleForm, roleId: Number(e.target.value) })}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">Select role</option>
              {rolesCatalog.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name} ({r.code})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">
              Department Scope (leave empty for organization-wide)
            </label>
            <select
              value={roleForm.departmentId ?? ''}
              onChange={(e) =>
                setRoleForm({
                  ...roleForm,
                  departmentId: e.target.value ? Number(e.target.value) : null,
                })
              }
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">Organization-wide</option>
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
              value={roleForm.startDate}
              onChange={(e) => setRoleForm({ ...roleForm, startDate: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setAssignRoleOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={assignRoleMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              Assign Role
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={pendingRevoke !== null}
        title="Revoke Role Assignment"
        message={`Revoke ${pendingRevoke?.roleName ?? ''} from ${emp.firstName} ${emp.lastName}?`}
        confirmLabel="Revoke"
        destructive
        loading={revokeRoleMutation.isPending}
        onCancel={() => setPendingRevoke(null)}
        onConfirm={() => pendingRevoke && revokeRoleMutation.mutate(pendingRevoke.id)}
      />
    </div>
  );
}

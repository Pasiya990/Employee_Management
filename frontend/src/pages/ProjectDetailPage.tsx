import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Loader2, Pencil, Power, Users } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import {
  PROJECT_TRANSITIONS,
  type ProjectStatus,
  type ProjectView,
  type UpdateProjectRequest,
} from '@/types/work';
import type { DepartmentView } from '@/types/hr';
import type { PageResponse } from '@/types/api';

export function ProjectDetailPage() {
  const { id } = useParams<{ id: string }>();
  const projectId = Number(id);
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canUpdate = hasPermission('PROJECT_UPDATE');
  const canDelete = hasPermission('PROJECT_DELETE');
  const canViewDepartments = hasPermission('DEPARTMENT_VIEW');

  const [editOpen, setEditOpen] = useState(false);
  const [deptsOpen, setDeptsOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);
  const [statusTarget, setStatusTarget] = useState<ProjectStatus | ''>('');
  const [completionDate, setCompletionDate] = useState(new Date().toISOString().slice(0, 10));
  const [selectedDeptIds, setSelectedDeptIds] = useState<number[]>([]);
  const [editForm, setEditForm] = useState<UpdateProjectRequest | null>(null);

  const projectQuery = useQuery({
    queryKey: ['projects', projectId],
    queryFn: () => apiClient.get<ProjectView>(`/api/v1/projects/${projectId}`),
    enabled: Number.isFinite(projectId) && projectId > 0,
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments', 'all-active'],
    queryFn: () =>
      apiClient.get<PageResponse<DepartmentView>>('/api/v1/departments?active=true&page=0&size=100'),
    enabled: canViewDepartments && (editOpen || deptsOpen),
  });

  const updateMutation = useMutation({
    mutationFn: (payload: UpdateProjectRequest) =>
      apiClient.put<ProjectView>(`/api/v1/projects/${projectId}`, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      pushToast({ variant: 'success', title: 'Project updated' });
      setEditOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Update failed',
        message: err instanceof ApiError ? err.message : 'Unable to update project.',
      });
    },
  });

  const deptsMutation = useMutation({
    mutationFn: (departmentIds: number[]) =>
      apiClient.put<ProjectView>(`/api/v1/projects/${projectId}/departments`, { departmentIds }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      pushToast({ variant: 'success', title: 'Participating departments updated' });
      setDeptsOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Update failed',
        message: err instanceof ApiError ? err.message : 'Unable to update departments.',
      });
    },
  });

  const statusMutation = useMutation({
    mutationFn: (payload: { status: ProjectStatus; actualCompletionDate?: string | null }) =>
      apiClient.patch<ProjectView>(`/api/v1/projects/${projectId}/status`, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      pushToast({ variant: 'success', title: 'Project status updated' });
      setStatusTarget('');
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Status change failed',
        message: err instanceof ApiError ? err.message : 'Unable to change status.',
      });
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: () => apiClient.patch<ProjectView>(`/api/v1/projects/${projectId}/deactivate`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      pushToast({ variant: 'success', title: 'Project deactivated' });
      setDeactivateOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Deactivation failed',
        message: err instanceof ApiError ? err.message : 'Unable to deactivate project.',
      });
    },
  });

  if (projectQuery.isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      </div>
    );
  }

  if (projectQuery.isError || !projectQuery.data) {
    return (
      <div className="mx-auto max-w-3xl rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-red-600">
          {projectQuery.error instanceof ApiError ? projectQuery.error.message : 'Project not found.'}
        </p>
        <Link to="/projects" className="mt-4 inline-block text-sm font-medium text-brand-600">
          Back to projects
        </Link>
      </div>
    );
  }

  const project = projectQuery.data;
  const allowedTransitions = PROJECT_TRANSITIONS[project.status] ?? [];
  const departments = departmentsQuery.data?.content ?? [];

  const openEdit = () => {
    setEditForm({
      name: project.name,
      code: project.code,
      description: project.description ?? '',
      objectives: project.objectives ?? '',
      ownerDepartmentId: project.ownerDepartmentId,
      startDate: project.startDate,
      expectedEndDate: project.expectedEndDate,
      actualCompletionDate: project.actualCompletionDate,
    });
    setEditOpen(true);
  };

  const openDepts = () => {
    setSelectedDeptIds(project.participatingDepartments.map((d) => d.id));
    setDeptsOpen(true);
  };

  const handleEditSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!editForm) return;
    updateMutation.mutate({
      ...editForm,
      description: editForm.description?.trim() || undefined,
      objectives: editForm.objectives?.trim() || undefined,
    });
  };

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            to="/projects"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to projects
          </Link>
          <div className="mt-2 flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">{project.name}</h1>
            <StatusBadge status={project.status} />
            {!project.active && <StatusBadge status="INACTIVE" />}
          </div>
          <p className="mt-0.5 font-mono text-xs text-slate-500">Code: {project.code}</p>
        </div>

        <div className="flex flex-wrap gap-2">
          {canUpdate && project.active && (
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
                onClick={openDepts}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <Users className="h-3.5 w-3.5" />
                Departments
              </button>
            </>
          )}
          {canDelete && project.active && (
            <button
              type="button"
              onClick={() => setDeactivateOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-white px-3 py-2 text-xs font-medium text-red-700 hover:bg-red-50"
            >
              <Power className="h-3.5 w-3.5" />
              Deactivate
            </button>
          )}
        </div>
      </div>

      {/* Overview */}
      <section className="grid gap-4 rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Owning Department</p>
          <p className="mt-1 text-sm font-medium text-slate-900">{project.ownerDepartmentName}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Start Date</p>
          <p className="mt-1 text-sm text-slate-900">{project.startDate}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Expected End</p>
          <p className="mt-1 text-sm text-slate-900">{project.expectedEndDate}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Actual Completion</p>
          <p className="mt-1 text-sm text-slate-900">{project.actualCompletionDate ?? '—'}</p>
        </div>
      </section>

      {/* Status Transition */}
      {canUpdate && project.active && allowedTransitions.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-sm font-semibold text-slate-900">Change Project Status</h2>
          <div className="mt-3 flex flex-wrap items-end gap-3">
            <div>
              <label className="block text-xs font-medium text-slate-600">Target Status</label>
              <select
                value={statusTarget}
                onChange={(e) => setStatusTarget(e.target.value as ProjectStatus)}
                className="mt-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
              >
                <option value="">Select status</option>
                {allowedTransitions.map((s) => (
                  <option key={s} value={s}>
                    {s.replace(/_/g, ' ')}
                  </option>
                ))}
              </select>
            </div>
            {statusTarget === 'COMPLETED' && (
              <div>
                <label className="block text-xs font-medium text-slate-600">Completion Date</label>
                <input
                  type="date"
                  value={completionDate}
                  onChange={(e) => setCompletionDate(e.target.value)}
                  className="mt-1 rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
                />
              </div>
            )}
            <button
              type="button"
              disabled={!statusTarget || statusMutation.isPending}
              onClick={() =>
                statusTarget &&
                statusMutation.mutate({
                  status: statusTarget,
                  actualCompletionDate: statusTarget === 'COMPLETED' ? completionDate : null,
                })
              }
              className="rounded-lg bg-slate-900 px-4 py-1.5 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              Update Status
            </button>
          </div>
        </section>
      )}

      {/* Details & Participating Departments */}
      <div className="grid gap-6 lg:grid-cols-3">
        <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-2">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Description</h2>
            <p className="mt-1.5 text-sm text-slate-600">
              {project.description ?? 'No description provided.'}
            </p>
          </div>
          <div className="border-t border-slate-100 pt-4">
            <h2 className="text-sm font-semibold text-slate-900">Objectives</h2>
            <p className="mt-1.5 text-sm text-slate-600">
              {project.objectives ?? 'No objectives provided.'}
            </p>
          </div>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="text-sm font-semibold text-slate-900">Participating Departments</h2>
          <ul className="mt-3 space-y-2">
            {project.participatingDepartments.map((d) => (
              <li
                key={d.id}
                className="flex items-center justify-between rounded-lg border border-slate-100 bg-slate-50 px-3 py-2 text-sm"
              >
                <span className="font-medium text-slate-900">{d.name}</span>
                {d.id === project.ownerDepartmentId && (
                  <span className="rounded-full bg-brand-100 px-2 py-0.5 text-[10px] font-semibold text-brand-700">
                    OWNER
                  </span>
                )}
              </li>
            ))}
          </ul>
        </section>
      </div>

      {/* Edit Modal */}
      <Modal open={editOpen} title="Edit Project" onClose={() => setEditOpen(false)} maxWidth="max-w-xl">
        {editForm && (
          <form onSubmit={handleEditSubmit} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-medium text-slate-700">Code *</label>
                <input
                  type="text"
                  required
                  value={editForm.code}
                  onChange={(e) => setEditForm({ ...editForm, code: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Name *</label>
                <input
                  type="text"
                  required
                  value={editForm.name}
                  onChange={(e) => setEditForm({ ...editForm, name: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Start Date *</label>
                <input
                  type="date"
                  required
                  value={editForm.startDate}
                  onChange={(e) => setEditForm({ ...editForm, startDate: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Expected End *</label>
                <input
                  type="date"
                  required
                  value={editForm.expectedEndDate}
                  onChange={(e) => setEditForm({ ...editForm, expectedEndDate: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Description</label>
              <textarea
                rows={2}
                value={editForm.description ?? ''}
                onChange={(e) => setEditForm({ ...editForm, description: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Objectives</label>
              <textarea
                rows={2}
                value={editForm.objectives ?? ''}
                onChange={(e) => setEditForm({ ...editForm, objectives: e.target.value })}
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
                className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
              >
                Save Changes
              </button>
            </div>
          </form>
        )}
      </Modal>

      {/* Departments Modal */}
      <Modal
        open={deptsOpen}
        title="Manage Participating Departments"
        onClose={() => setDeptsOpen(false)}
      >
        <p className="mb-3 text-xs text-slate-500">
          The owning department ({project.ownerDepartmentName}) is always included.
        </p>
        <div className="flex max-h-56 flex-wrap gap-2 overflow-y-auto rounded-lg border border-slate-200 p-3">
          {departments.map((d) => {
            const isOwner = d.id === project.ownerDepartmentId;
            const selected = isOwner || selectedDeptIds.includes(d.id);
            return (
              <button
                key={d.id}
                type="button"
                disabled={isOwner}
                onClick={() =>
                  setSelectedDeptIds((prev) =>
                    prev.includes(d.id) ? prev.filter((x) => x !== d.id) : [...prev, d.id],
                  )
                }
                className={`rounded-full border px-3 py-1 text-xs font-medium ${
                  selected
                    ? 'border-brand-600 bg-brand-50 text-brand-700'
                    : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                } disabled:opacity-75`}
              >
                {d.name} {isOwner ? '(Owner)' : ''}
              </button>
            );
          })}
        </div>
        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            onClick={() => setDeptsOpen(false)}
            className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={deptsMutation.isPending}
            onClick={() =>
              deptsMutation.mutate(
                Array.from(new Set([project.ownerDepartmentId, ...selectedDeptIds])),
              )
            }
            className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
          >
            Save Departments
          </button>
        </div>
      </Modal>

      <ConfirmDialog
        open={deactivateOpen}
        title="Deactivate Project"
        message={`Are you sure you want to deactivate ${project.name}?`}
        confirmLabel="Deactivate"
        destructive
        loading={deactivateMutation.isPending}
        onCancel={() => setDeactivateOpen(false)}
        onConfirm={() => deactivateMutation.mutate()}
      />
    </div>
  );
}

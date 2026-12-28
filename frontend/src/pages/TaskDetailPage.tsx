import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  CheckCircle2,
  Clock,
  Loader2,
  Pencil,
  Power,
  Send,
  XCircle,
} from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import {
  TASK_DIRECT_TRANSITIONS,
  TASK_PRIORITIES,
  type TaskHistoryView,
  type TaskPriority,
  type TaskStatus,
  type TaskView,
  type UpdateTaskRequest,
} from '@/types/work';

type WorkflowAction = 'submit' | 'approve' | 'reject' | null;

export function TaskDetailPage() {
  const { id } = useParams<{ id: string }>();
  const taskId = Number(id);
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canUpdate = hasPermission('TASK_UPDATE');
  const canSubmit = hasPermission('TASK_SUBMIT');
  const canApprove = hasPermission('TASK_APPROVE');
  const canReject = hasPermission('TASK_REJECT');

  const [editOpen, setEditOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);
  const [workflowAction, setWorkflowAction] = useState<WorkflowAction>(null);
  const [workflowComment, setWorkflowComment] = useState('');
  const [statusTarget, setStatusTarget] = useState<TaskStatus | ''>('');
  const [statusComment, setStatusComment] = useState('');
  const [editForm, setEditForm] = useState<UpdateTaskRequest | null>(null);

  const taskQuery = useQuery({
    queryKey: ['tasks', taskId],
    queryFn: () => apiClient.get<TaskView>(`/api/v1/tasks/${taskId}`),
    enabled: Number.isFinite(taskId) && taskId > 0,
  });

  const historyQuery = useQuery({
    queryKey: ['tasks', taskId, 'status-history'],
    queryFn: () => apiClient.get<TaskHistoryView[]>(`/api/v1/tasks/${taskId}/status-history`),
    enabled: Number.isFinite(taskId) && taskId > 0,
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['tasks'] });
  };

  const updateMutation = useMutation({
    mutationFn: (payload: UpdateTaskRequest) =>
      apiClient.put<TaskView>(`/api/v1/tasks/${taskId}`, payload),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Task updated' });
      setEditOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Update failed',
        message: err instanceof ApiError ? err.message : 'Unable to update task.',
      });
    },
  });

  const statusMutation = useMutation({
    mutationFn: (payload: { status: TaskStatus; comment?: string }) =>
      apiClient.patch<TaskView>(`/api/v1/tasks/${taskId}/status`, payload),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Task status updated' });
      setStatusTarget('');
      setStatusComment('');
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Status change failed',
        message: err instanceof ApiError ? err.message : 'Unable to update status.',
      });
    },
  });

  const workflowMutation = useMutation({
    mutationFn: ({ action, comment }: { action: Exclude<WorkflowAction, null>; comment: string }) => {
      const endpoint =
        action === 'submit'
          ? `/api/v1/tasks/${taskId}/submit-for-review`
          : action === 'approve'
            ? `/api/v1/tasks/${taskId}/approve`
            : `/api/v1/tasks/${taskId}/reject`;
      // Backend requires a non-null JSON body (CommentRequest)
      return apiClient.post<TaskView>(endpoint, { comment: comment.trim() || null });
    },
    onSuccess: (_, vars) => {
      invalidate();
      pushToast({
        variant: 'success',
        title:
          vars.action === 'submit'
            ? 'Submitted for review'
            : vars.action === 'approve'
              ? 'Task approved'
              : 'Task rejected',
      });
      setWorkflowAction(null);
      setWorkflowComment('');
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Action failed',
        message: err instanceof ApiError ? err.message : 'Unable to complete workflow action.',
      });
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: () => apiClient.patch<TaskView>(`/api/v1/tasks/${taskId}/deactivate`),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Task deactivated' });
      setDeactivateOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Deactivation failed',
        message: err instanceof ApiError ? err.message : 'Unable to deactivate task.',
      });
    },
  });

  if (taskQuery.isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      </div>
    );
  }

  if (taskQuery.isError || !taskQuery.data) {
    return (
      <div className="mx-auto max-w-3xl rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-red-600">
          {taskQuery.error instanceof ApiError ? taskQuery.error.message : 'Task not found.'}
        </p>
        <Link to="/tasks" className="mt-4 inline-block text-sm font-medium text-brand-600">
          Back to tasks
        </Link>
      </div>
    );
  }

  const task = taskQuery.data;
  const directTransitions = TASK_DIRECT_TRANSITIONS[task.status] ?? [];
  const showSubmit =
    canSubmit && task.active && (task.status === 'IN_PROGRESS' || task.status === 'REJECTED');
  const showApprove = canApprove && task.active && task.status === 'IN_REVIEW';
  const showReject = canReject && task.active && task.status === 'IN_REVIEW';

  const openEdit = () => {
    setEditForm({
      name: task.name,
      description: task.description ?? '',
      dueDate: task.dueDate,
      priority: task.priority,
    });
    setEditOpen(true);
  };

  const handleEditSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!editForm) return;
    updateMutation.mutate({
      ...editForm,
      description: editForm.description?.trim() || undefined,
      dueDate: editForm.dueDate || null,
    });
  };

  const history = historyQuery.data ?? [];

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            to="/tasks"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to tasks
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">{task.name}</h1>
            <StatusBadge status={task.status} />
            <StatusBadge status={task.priority} />
            {!task.active && <StatusBadge status="INACTIVE" />}
          </div>
          <p className="mt-0.5 font-mono text-xs text-slate-500">Code: {task.code}</p>
        </div>

        <div className="flex flex-wrap gap-2">
          {showSubmit && (
            <button
              type="button"
              onClick={() => setWorkflowAction('submit')}
              className="inline-flex items-center gap-1.5 rounded-lg bg-violet-600 px-3 py-2 text-xs font-semibold text-white hover:bg-violet-700"
            >
              <Send className="h-3.5 w-3.5" />
              Submit for Review
            </button>
          )}
          {showApprove && (
            <button
              type="button"
              onClick={() => setWorkflowAction('approve')}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-700"
            >
              <CheckCircle2 className="h-3.5 w-3.5" />
              Approve
            </button>
          )}
          {showReject && (
            <button
              type="button"
              onClick={() => setWorkflowAction('reject')}
              className="inline-flex items-center gap-1.5 rounded-lg bg-red-600 px-3 py-2 text-xs font-semibold text-white hover:bg-red-700"
            >
              <XCircle className="h-3.5 w-3.5" />
              Reject
            </button>
          )}
          {canUpdate && task.active && (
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
                onClick={() => setDeactivateOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-white px-3 py-2 text-xs font-medium text-red-700 hover:bg-red-50"
              >
                <Power className="h-3.5 w-3.5" />
                Deactivate
              </button>
            </>
          )}
        </div>
      </div>

      {/* Overview */}
      <section className="grid gap-4 rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Project</p>
          <p className="mt-1 text-sm text-slate-900">
            {task.projectId ? (
              <Link to={`/projects/${task.projectId}`} className="text-brand-700 hover:underline">
                Project #{task.projectId}
              </Link>
            ) : (
              'Standalone'
            )}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Owning Dept</p>
          <p className="mt-1 text-sm text-slate-900">Dept #{task.ownerDepartmentId}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Due Date</p>
          <p className="mt-1 text-sm text-slate-900">{task.dueDate ?? '—'}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-slate-500 uppercase">Assignees</p>
          <p className="mt-1 text-sm text-slate-900">
            {task.assigneeEmployeeIds.length} assigned
            {task.taskLeadEmployeeId ? ` (Lead #${task.taskLeadEmployeeId})` : ''}
          </p>
        </div>
      </section>

      {/* Direct status change */}
      {canUpdate && task.active && directTransitions.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-sm font-semibold text-slate-900">Update Status</h2>
          <div className="mt-3 flex flex-wrap items-end gap-3">
            <div>
              <label className="block text-xs font-medium text-slate-600">Target Status</label>
              <select
                value={statusTarget}
                onChange={(e) => setStatusTarget(e.target.value as TaskStatus)}
                className="mt-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
              >
                <option value="">Select status</option>
                {directTransitions.map((s) => (
                  <option key={s} value={s}>
                    {s.replace(/_/g, ' ')}
                  </option>
                ))}
              </select>
            </div>
            <div className="min-w-[200px] flex-1">
              <label className="block text-xs font-medium text-slate-600">Comment (optional)</label>
              <input
                type="text"
                maxLength={500}
                value={statusComment}
                onChange={(e) => setStatusComment(e.target.value)}
                placeholder="Reason for status change"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              />
            </div>
            <button
              type="button"
              disabled={!statusTarget || statusMutation.isPending}
              onClick={() =>
                statusTarget &&
                statusMutation.mutate({
                  status: statusTarget,
                  comment: statusComment.trim() || undefined,
                })
              }
              className="rounded-lg bg-slate-900 px-4 py-1.5 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              Apply
            </button>
          </div>
        </section>
      )}

      {/* Description & History */}
      <div className="grid gap-6 lg:grid-cols-3">
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-2">
          <h2 className="text-sm font-semibold text-slate-900">Description</h2>
          <p className="mt-2 text-sm text-slate-600 whitespace-pre-wrap">
            {task.description ?? 'No description provided.'}
          </p>
          {task.approvedByEmployeeId && (
            <div className="mt-6 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-xs text-emerald-800">
              Approved by Employee #{task.approvedByEmployeeId}
              {task.approvedAt ? ` on ${new Date(task.approvedAt).toLocaleString()}` : ''}
            </div>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center gap-2">
            <Clock className="h-4 w-4 text-slate-500" />
            <h2 className="text-sm font-semibold text-slate-900">Status History</h2>
          </div>
          {historyQuery.isLoading ? (
            <Loader2 className="mt-4 h-5 w-5 animate-spin text-slate-400" />
          ) : history.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No status history recorded.</p>
          ) : (
            <ol className="mt-4 space-y-4 border-l-2 border-slate-200 pl-4">
              {history.map((h, i) => (
                <li key={`${h.changedAt}-${i}`} className="relative text-xs">
                  <span className="absolute top-1 -left-[21px] h-2.5 w-2.5 rounded-full bg-brand-600 ring-4 ring-white" />
                  <p className="font-semibold text-slate-900">
                    {h.fromStatus ? `${h.fromStatus.replace(/_/g, ' ')} → ` : ''}
                    {h.toStatus.replace(/_/g, ' ')}
                  </p>
                  <p className="mt-0.5 text-slate-500">
                    {new Date(h.changedAt).toLocaleString()}
                    {h.actorEmployeeId ? ` · Emp #${h.actorEmployeeId}` : ''}
                  </p>
                  {h.comment && <p className="mt-1 text-slate-700">{h.comment}</p>}
                </li>
              ))}
            </ol>
          )}
        </section>
      </div>

      {/* Edit Modal */}
      <Modal open={editOpen} title="Edit Task" onClose={() => setEditOpen(false)}>
        {editForm && (
          <form onSubmit={handleEditSubmit} className="space-y-4">
            <div>
              <label className="block text-xs font-medium text-slate-700">Name *</label>
              <input
                type="text"
                required
                maxLength={200}
                value={editForm.name}
                onChange={(e) => setEditForm({ ...editForm, name: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-medium text-slate-700">Priority *</label>
                <select
                  value={editForm.priority}
                  onChange={(e) =>
                    setEditForm({ ...editForm, priority: e.target.value as TaskPriority })
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  {TASK_PRIORITIES.map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Due Date</label>
                <input
                  type="date"
                  value={editForm.dueDate ?? ''}
                  onChange={(e) => setEditForm({ ...editForm, dueDate: e.target.value || null })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Description</label>
              <textarea
                rows={3}
                maxLength={4000}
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
                className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
              >
                Save Changes
              </button>
            </div>
          </form>
        )}
      </Modal>

      {/* Workflow Action Modal (Submit / Approve / Reject) */}
      <Modal
        open={workflowAction !== null}
        title={
          workflowAction === 'submit'
            ? 'Submit Task for Review'
            : workflowAction === 'approve'
              ? 'Approve Task'
              : 'Reject Task'
        }
        onClose={() => setWorkflowAction(null)}
        maxWidth="max-w-md"
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (workflowAction) {
              workflowMutation.mutate({ action: workflowAction, comment: workflowComment });
            }
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Comment (optional)</label>
            <textarea
              rows={3}
              maxLength={500}
              value={workflowComment}
              onChange={(e) => setWorkflowComment(e.target.value)}
              placeholder="Add context or feedback…"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setWorkflowAction(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={workflowMutation.isPending}
              className={`rounded-lg px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${
                workflowAction === 'reject'
                  ? 'bg-red-600 hover:bg-red-700'
                  : workflowAction === 'approve'
                    ? 'bg-emerald-600 hover:bg-emerald-700'
                    : 'bg-violet-600 hover:bg-violet-700'
              }`}
            >
              {workflowAction === 'submit'
                ? 'Submit'
                : workflowAction === 'approve'
                  ? 'Approve'
                  : 'Reject'}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deactivateOpen}
        title="Deactivate Task"
        message={`Are you sure you want to deactivate ${task.name}?`}
        confirmLabel="Deactivate"
        destructive
        loading={deactivateMutation.isPending}
        onCancel={() => setDeactivateOpen(false)}
        onConfirm={() => deactivateMutation.mutate()}
      />
    </div>
  );
}

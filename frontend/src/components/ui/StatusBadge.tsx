const STATUS_STYLES: Record<string, string> = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  ON_LEAVE: 'bg-amber-50 text-amber-700 border-amber-200',
  INACTIVE: 'bg-slate-100 text-slate-700 border-slate-200',
  RESIGNED: 'bg-orange-50 text-orange-700 border-orange-200',
  TERMINATED: 'bg-red-50 text-red-700 border-red-200',
  // Projects & Tasks
  PLANNED: 'bg-slate-100 text-slate-700 border-slate-200',
  ON_HOLD: 'bg-amber-50 text-amber-700 border-amber-200',
  COMPLETED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  CANCELLED: 'bg-red-50 text-red-700 border-red-200',
  TODO: 'bg-slate-100 text-slate-700 border-slate-200',
  IN_PROGRESS: 'bg-blue-50 text-blue-700 border-blue-200',
  BLOCKED: 'bg-orange-50 text-orange-700 border-orange-200',
  IN_REVIEW: 'bg-violet-50 text-violet-700 border-violet-200',
  REJECTED: 'bg-red-50 text-red-700 border-red-200',
  // Priorities
  LOW: 'bg-slate-100 text-slate-700 border-slate-200',
  MEDIUM: 'bg-blue-50 text-blue-700 border-blue-200',
  HIGH: 'bg-amber-50 text-amber-700 border-amber-200',
  URGENT: 'bg-red-50 text-red-700 border-red-200',
  // Performance
  DRAFT: 'bg-slate-100 text-slate-700 border-slate-200',
  OPEN: 'bg-blue-50 text-blue-700 border-blue-200',
  CLOSED: 'bg-slate-200 text-slate-700 border-slate-300',
  SELF_SUBMITTED: 'bg-amber-50 text-amber-700 border-amber-200',
  EVALUATED: 'bg-violet-50 text-violet-700 border-violet-200',
  APPROVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  ACHIEVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
};

export function StatusBadge({ status }: { status: string }) {
  const style = STATUS_STYLES[status] ?? 'bg-slate-100 text-slate-700 border-slate-200';
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${style}`}
    >
      {status.replace(/_/g, ' ')}
    </span>
  );
}

import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CheckCircle2, Clock, Loader2, Plus } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import {
  EVIDENCE_TYPES,
  type EvaluationRequest,
  type EvidenceRequest,
  type ObjectiveRequest,
  type PeriodView,
  type PerformanceEvidenceType,
  type ReviewView,
} from '@/types/performance';

export function PerformanceReviewDetailPage() {
  const { reviewId: rawId } = useParams<{ reviewId: string }>();
  const reviewId = Number(rawId);
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canSelfAssess = hasPermission('PERFORMANCE_SELF_ASSESS');
  const canEvaluate = hasPermission('PERFORMANCE_EVALUATE');
  const canApprove = hasPermission('PERFORMANCE_APPROVE');

  const [evalMode, setEvalMode] = useState<'SELF' | 'MANAGER' | null>(null);
  const [summary, setSummary] = useState('');
  const [strengths, setStrengths] = useState('');
  const [improvementAreas, setImprovementAreas] = useState('');
  const [developmentRecommendations, setDevelopmentRecommendations] = useState('');
  const [scoresMap, setScoresMap] = useState<Record<number, { score: number; comment: string }>>({});

  const [approveOpen, setApproveOpen] = useState(false);
  const [objectiveOpen, setObjectiveOpen] = useState(false);
  const [evidenceOpen, setEvidenceOpen] = useState(false);

  const [objectiveForm, setObjectiveForm] = useState<ObjectiveRequest>({
    name: '',
    description: '',
    measure: '',
    targetValue: 100,
    currentValue: 0,
    unit: '%',
  });
  const [evidenceForm, setEvidenceForm] = useState<EvidenceRequest>({
    type: 'OTHER',
    contribution: '',
  });

  const reviewQuery = useQuery({
    queryKey: ['performance', 'reviews', reviewId],
    queryFn: () => apiClient.get<ReviewView>(`/api/v1/performance/reviews/${reviewId}`),
    enabled: Number.isFinite(reviewId) && reviewId > 0,
  });

  const periodsQuery = useQuery({
    queryKey: ['performance', 'periods'],
    queryFn: () => apiClient.get<PeriodView[]>('/api/v1/performance/periods'),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['performance'] });
  };

  const evalMutation = useMutation({
    mutationFn: ({ mode, payload }: { mode: 'SELF' | 'MANAGER'; payload: EvaluationRequest }) => {
      const path =
        mode === 'SELF'
          ? `/api/v1/performance/reviews/${reviewId}/self-assessment`
          : `/api/v1/performance/reviews/${reviewId}/evaluation`;
      return apiClient.post(path, payload);
    },
    onSuccess: (_, vars) => {
      invalidate();
      pushToast({
        variant: 'success',
        title: vars.mode === 'SELF' ? 'Self-assessment submitted' : 'Manager evaluation submitted',
      });
      setEvalMode(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Submission failed',
        message: err instanceof ApiError ? err.message : 'Unable to submit evaluation.',
      });
    },
  });

  const approveMutation = useMutation({
    mutationFn: () => apiClient.post(`/api/v1/performance/reviews/${reviewId}/approve`),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Review approved' });
      setApproveOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Approval failed',
        message: err instanceof ApiError ? err.message : 'Unable to approve review.',
      });
    },
  });

  const objectiveMutation = useMutation({
    mutationFn: (payload: ObjectiveRequest) =>
      apiClient.post(`/api/v1/performance/reviews/${reviewId}/objectives`, payload),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Objective added' });
      setObjectiveOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Failed to add objective',
        message: err instanceof ApiError ? err.message : 'Unable to add objective.',
      });
    },
  });

  const evidenceMutation = useMutation({
    mutationFn: (payload: EvidenceRequest) =>
      apiClient.post(`/api/v1/performance/reviews/${reviewId}/evidence`, payload),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Evidence recorded' });
      setEvidenceOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Failed to record evidence',
        message: err instanceof ApiError ? err.message : 'Unable to record evidence.',
      });
    },
  });

  if (reviewQuery.isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      </div>
    );
  }

  if (reviewQuery.isError || !reviewQuery.data) {
    return (
      <div className="mx-auto max-w-3xl rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-red-600">
          {reviewQuery.error instanceof ApiError ? reviewQuery.error.message : 'Review not found.'}
        </p>
        <Link to="/performance" className="mt-4 inline-block text-sm font-medium text-brand-600">
          Back to performance
        </Link>
      </div>
    );
  }

  const review = reviewQuery.data;
  const period = (periodsQuery.data ?? []).find((p) => p.id === review.periodId);
  const criteria = period?.criteria ?? [];

  const openEvaluationModal = (mode: 'SELF' | 'MANAGER') => {
    const initial: Record<number, { score: number; comment: string }> = {};
    for (const c of criteria) {
      initial[c.id] = { score: 3, comment: '' };
    }
    setScoresMap(initial);
    setSummary('');
    setStrengths('');
    setImprovementAreas('');
    setDevelopmentRecommendations('');
    setEvalMode(mode);
  };

  const handleEvalSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!evalMode) return;
    evalMutation.mutate({
      mode: evalMode,
      payload: {
        summary: summary.trim(),
        strengths: strengths.trim() || undefined,
        improvementAreas: improvementAreas.trim() || undefined,
        developmentRecommendations: developmentRecommendations.trim() || undefined,
        scores: criteria.map((c) => ({
          criterionId: c.id,
          score: scoresMap[c.id]?.score ?? 3,
          comment: scoresMap[c.id]?.comment.trim() || undefined,
        })),
      },
    });
  };

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            to="/performance"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to performance
          </Link>
          <div className="mt-2 flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              {review.employeeName}
            </h1>
            <StatusBadge status={review.status} />
          </div>
          <p className="mt-0.5 text-sm text-slate-600">
            {review.employeeNumber} · {review.periodName}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          {canSelfAssess && review.status === 'DRAFT' && (
            <button
              type="button"
              onClick={() => openEvaluationModal('SELF')}
              className="rounded-lg bg-brand-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-brand-700"
            >
              Submit Self-Assessment
            </button>
          )}
          {canEvaluate && (review.status === 'DRAFT' || review.status === 'SELF_SUBMITTED') && (
            <button
              type="button"
              onClick={() => openEvaluationModal('MANAGER')}
              className="rounded-lg bg-violet-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-violet-700"
            >
              Submit Evaluation
            </button>
          )}
          {canApprove && review.status === 'EVALUATED' && (
            <button
              type="button"
              onClick={() => setApproveOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-emerald-700"
            >
              <CheckCircle2 className="h-3.5 w-3.5" />
              Approve Review
            </button>
          )}
        </div>
      </div>

      {/* Evaluations */}
      <section className="space-y-4">
        <h2 className="text-base font-semibold text-slate-900">Evaluations</h2>
        {review.evaluations.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white py-8 text-center text-sm text-slate-500">
            No evaluations submitted yet.
          </div>
        ) : (
          <div className="grid gap-4 lg:grid-cols-2">
            {review.evaluations.map((ev) => (
              <div
                key={ev.id}
                className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
              >
                <div className="flex items-center justify-between">
                  <span className="text-sm font-semibold text-slate-900">{ev.type} Evaluation</span>
                  <span className="rounded-full bg-brand-50 px-2.5 py-0.5 text-xs font-bold text-brand-700">
                    Score: {ev.overallScore} / 5
                  </span>
                </div>
                <p className="mt-2 text-sm text-slate-700">{ev.summary}</p>
                {ev.strengths && (
                  <p className="mt-2 text-xs text-slate-600">
                    <strong>Strengths:</strong> {ev.strengths}
                  </p>
                )}
                {ev.improvementAreas && (
                  <p className="mt-1 text-xs text-slate-600">
                    <strong>Improvement areas:</strong> {ev.improvementAreas}
                  </p>
                )}
                <ul className="mt-3 divide-y divide-slate-100 border-t border-slate-100 pt-2">
                  {ev.scores.map((s) => (
                    <li key={s.criterionId} className="flex justify-between py-1.5 text-xs">
                      <span className="text-slate-700">{s.criterionName}</span>
                      <span className="font-semibold text-slate-900">
                        {s.score}/5 ({s.weightPercent}%)
                      </span>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Objectives & Evidence */}
      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-slate-900">Objectives</h2>
            {(canSelfAssess || canEvaluate) && review.status !== 'APPROVED' && (
              <button
                type="button"
                onClick={() => setObjectiveOpen(true)}
                className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <Plus className="h-3.5 w-3.5" />
                Add
              </button>
            )}
          </div>
          {review.objectives.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No objectives recorded.</p>
          ) : (
            <ul className="mt-3 space-y-3">
              {review.objectives.map((o) => (
                <li key={o.id} className="rounded-lg border border-slate-100 bg-slate-50 p-3">
                  <div className="flex items-center justify-between">
                    <p className="text-sm font-medium text-slate-900">{o.name}</p>
                    <StatusBadge status={o.status} />
                  </div>
                  <p className="mt-1 text-xs text-slate-600">
                    {o.currentValue} / {o.targetValue} {o.unit} ({o.progressPercent}%)
                  </p>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-slate-900">Evidence</h2>
            {(canSelfAssess || canEvaluate) && review.status !== 'APPROVED' && (
              <button
                type="button"
                onClick={() => setEvidenceOpen(true)}
                className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <Plus className="h-3.5 w-3.5" />
                Add
              </button>
            )}
          </div>
          {review.evidence.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No evidence recorded.</p>
          ) : (
            <ul className="mt-3 space-y-3">
              {review.evidence.map((ev) => (
                <li key={ev.id} className="rounded-lg border border-slate-100 bg-slate-50 p-3">
                  <p className="text-xs font-semibold text-brand-700">{ev.type}</p>
                  <p className="mt-1 text-sm text-slate-800">{ev.contribution}</p>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {/* History */}
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2">
          <Clock className="h-4 w-4 text-slate-500" />
          <h2 className="text-sm font-semibold text-slate-900">Review History</h2>
        </div>
        {review.history.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">No history recorded.</p>
        ) : (
          <ol className="mt-4 space-y-3 border-l-2 border-slate-200 pl-4">
            {review.history.map((h) => (
              <li key={h.id} className="relative text-xs">
                <span className="absolute top-1 -left-[21px] h-2.5 w-2.5 rounded-full bg-brand-600 ring-4 ring-white" />
                <p className="font-semibold text-slate-900">
                  {h.fromStatus ? `${h.fromStatus.replace(/_/g, ' ')} → ` : ''}
                  {h.toStatus.replace(/_/g, ' ')}
                </p>
                <p className="text-slate-500">{new Date(h.occurredAt).toLocaleString()}</p>
                {h.details && <p className="mt-0.5 text-slate-700">{h.details}</p>}
              </li>
            ))}
          </ol>
        )}
      </section>

      {/* Evaluation Modal */}
      <Modal
        open={evalMode !== null}
        title={evalMode === 'SELF' ? 'Submit Self-Assessment' : 'Submit Manager Evaluation'}
        onClose={() => setEvalMode(null)}
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleEvalSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-700">Summary *</label>
            <textarea
              required
              rows={2}
              maxLength={2000}
              value={summary}
              onChange={(e) => setSummary(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-medium text-slate-700">Strengths</label>
              <textarea
                rows={2}
                maxLength={2000}
                value={strengths}
                onChange={(e) => setStrengths(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Improvement Areas</label>
              <textarea
                rows={2}
                maxLength={2000}
                value={improvementAreas}
                onChange={(e) => setImprovementAreas(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div className="space-y-3 border-t border-slate-100 pt-3">
            <h3 className="text-xs font-semibold text-slate-700 uppercase">Criteria Scores (1–5)</h3>
            {criteria.map((c) => (
              <div key={c.id} className="rounded-lg border border-slate-200 p-3">
                <div className="flex items-center justify-between gap-3">
                  <span className="text-sm font-medium text-slate-900">
                    {c.name} <span className="text-xs text-slate-500">({c.weightPercent}%)</span>
                  </span>
                  <select
                    value={scoresMap[c.id]?.score ?? 3}
                    onChange={(e) =>
                      setScoresMap((prev) => ({
                        ...prev,
                        [c.id]: {
                          score: Number(e.target.value),
                          comment: prev[c.id]?.comment ?? '',
                        },
                      }))
                    }
                    className="rounded-md border border-slate-300 bg-white px-2.5 py-1 text-sm"
                  >
                    {[1, 2, 3, 4, 5].map((n) => (
                      <option key={n} value={n}>
                        {n}
                      </option>
                    ))}
                  </select>
                </div>
                <input
                  type="text"
                  maxLength={1000}
                  placeholder="Optional comment"
                  value={scoresMap[c.id]?.comment ?? ''}
                  onChange={(e) =>
                    setScoresMap((prev) => ({
                      ...prev,
                      [c.id]: {
                        score: prev[c.id]?.score ?? 3,
                        comment: e.target.value,
                      },
                    }))
                  }
                  className="mt-2 w-full rounded-md border border-slate-200 px-2.5 py-1 text-xs"
                />
              </div>
            ))}
          </div>

          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setEvalMode(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={evalMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Submit
            </button>
          </div>
        </form>
      </Modal>

      {/* Objective Modal */}
      <Modal open={objectiveOpen} title="Add Objective" onClose={() => setObjectiveOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            objectiveMutation.mutate(objectiveForm);
          }}
          className="space-y-3"
        >
          <input
            type="text"
            required
            placeholder="Objective name *"
            value={objectiveForm.name}
            onChange={(e) => setObjectiveForm({ ...objectiveForm, name: e.target.value })}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <input
            type="text"
            required
            placeholder="Measure *"
            value={objectiveForm.measure}
            onChange={(e) => setObjectiveForm({ ...objectiveForm, measure: e.target.value })}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <div className="grid grid-cols-3 gap-2">
            <input
              type="number"
              required
              min={0.0001}
              step="any"
              placeholder="Target"
              value={objectiveForm.targetValue}
              onChange={(e) =>
                setObjectiveForm({ ...objectiveForm, targetValue: Number(e.target.value) })
              }
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              required
              min={0}
              step="any"
              placeholder="Current"
              value={objectiveForm.currentValue}
              onChange={(e) =>
                setObjectiveForm({ ...objectiveForm, currentValue: Number(e.target.value) })
              }
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="text"
              required
              placeholder="Unit"
              value={objectiveForm.unit}
              onChange={(e) => setObjectiveForm({ ...objectiveForm, unit: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setObjectiveOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={objectiveMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Add Objective
            </button>
          </div>
        </form>
      </Modal>

      {/* Evidence Modal */}
      <Modal open={evidenceOpen} title="Add Evidence" onClose={() => setEvidenceOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            evidenceMutation.mutate(evidenceForm);
          }}
          className="space-y-3"
        >
          <select
            value={evidenceForm.type}
            onChange={(e) =>
              setEvidenceForm({
                type: e.target.value as PerformanceEvidenceType,
                contribution: evidenceForm.contribution,
              })
            }
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            {EVIDENCE_TYPES.map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
          <textarea
            required
            rows={3}
            maxLength={2000}
            placeholder="Describe the contribution *"
            value={evidenceForm.contribution}
            onChange={(e) => setEvidenceForm({ ...evidenceForm, contribution: e.target.value })}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setEvidenceOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={evidenceMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Add Evidence
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={approveOpen}
        title="Approve Performance Review"
        message={`Approve the performance review for ${review.employeeName}?`}
        confirmLabel="Approve"
        loading={approveMutation.isPending}
        onCancel={() => setApproveOpen(false)}
        onConfirm={() => approveMutation.mutate()}
      />
    </div>
  );
}

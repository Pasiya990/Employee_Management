import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Calendar,
  Eye,
  Loader2,
  Plus,
  Search,
  Trash2,
  TrendingUp,
} from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import {
  PERFORMANCE_REVIEW_STATUSES,
  type CreateReviewRequest,
  type CriterionRequest,
  type PeriodRequest,
  type PeriodView,
  type ReviewView,
} from '@/types/performance';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

export function PerformancePage() {
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canManage = hasPermission('PERFORMANCE_MANAGE');
  const canEvaluate = hasPermission('PERFORMANCE_EVALUATE');

  const [periodFilter, setPeriodFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);

  const [periodModalOpen, setPeriodModalOpen] = useState(false);
  const [criterionPeriod, setCriterionPeriod] = useState<PeriodView | null>(null);
  const [reviewModalOpen, setReviewModalOpen] = useState(false);
  const [confirmAction, setConfirmAction] = useState<{
    kind: 'open' | 'close' | 'deleteCriterion';
    periodId: number;
    criterionId?: number;
    label: string;
  } | null>(null);

  const today = new Date().toISOString().slice(0, 10);
  const [periodForm, setPeriodForm] = useState<PeriodRequest>({
    name: '',
    startsOn: today,
    endsOn: today,
  });
  const [criterionForm, setCriterionForm] = useState<CriterionRequest>({
    code: '',
    name: '',
    description: '',
    weightPercent: 25,
    sortOrder: 0,
  });
  const [reviewForm, setReviewForm] = useState<CreateReviewRequest>({
    periodId: 0,
    employeeId: 0,
    departmentId: 0,
  });

  const periodsQuery = useQuery({
    queryKey: ['performance', 'periods'],
    queryFn: () => apiClient.get<PeriodView[]>('/api/v1/performance/periods'),
  });

  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (periodFilter) params.set('periodId', periodFilter);
  if (statusFilter) params.set('status', statusFilter);
  if (search) params.set('search', search);

  const reviewsQuery = useQuery({
    queryKey: ['performance', 'reviews', { page, periodFilter, statusFilter, search }],
    queryFn: () =>
      apiClient.get<PageResponse<ReviewView>>(`/api/v1/performance/reviews?${params}`),
  });

  const invalidateAll = () => {
    queryClient.invalidateQueries({ queryKey: ['performance'] });
  };

  const createPeriodMutation = useMutation({
    mutationFn: (payload: PeriodRequest) =>
      apiClient.post<PeriodView>('/api/v1/performance/periods', payload),
    onSuccess: () => {
      invalidateAll();
      pushToast({ variant: 'success', title: 'Review period created' });
      setPeriodModalOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Create failed',
        message: err instanceof ApiError ? err.message : 'Unable to create period.',
      });
    },
  });

  const periodLifecycleMutation = useMutation({
    mutationFn: ({ kind, periodId }: { kind: 'open' | 'close'; periodId: number }) =>
      apiClient.post<PeriodView>(`/api/v1/performance/periods/${periodId}/${kind}`),
    onSuccess: (_, vars) => {
      invalidateAll();
      pushToast({
        variant: 'success',
        title: vars.kind === 'open' ? 'Period opened' : 'Period closed',
      });
      setConfirmAction(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Action failed',
        message: err instanceof ApiError ? err.message : 'Unable to update period status.',
      });
    },
  });

  const addCriterionMutation = useMutation({
    mutationFn: ({ periodId, payload }: { periodId: number; payload: CriterionRequest }) =>
      apiClient.post(`/api/v1/performance/periods/${periodId}/criteria`, payload),
    onSuccess: () => {
      invalidateAll();
      pushToast({ variant: 'success', title: 'Criterion added' });
      setCriterionPeriod(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Failed to add criterion',
        message: err instanceof ApiError ? err.message : 'Unable to add criterion.',
      });
    },
  });

  const deleteCriterionMutation = useMutation({
    mutationFn: ({ periodId, criterionId }: { periodId: number; criterionId: number }) =>
      apiClient.delete(`/api/v1/performance/periods/${periodId}/criteria/${criterionId}`),
    onSuccess: () => {
      invalidateAll();
      pushToast({ variant: 'success', title: 'Criterion deleted' });
      setConfirmAction(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Delete failed',
        message: err instanceof ApiError ? err.message : 'Unable to delete criterion.',
      });
    },
  });

  const createReviewMutation = useMutation({
    mutationFn: (payload: CreateReviewRequest) =>
      apiClient.post<ReviewView>('/api/v1/performance/reviews', payload),
    onSuccess: () => {
      invalidateAll();
      pushToast({ variant: 'success', title: 'Performance review created' });
      setReviewModalOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Create review failed',
        message: err instanceof ApiError ? err.message : 'Unable to create review.',
      });
    },
  });

  const periods = periodsQuery.data ?? [];
  const openPeriods = periods.filter((p) => p.status === 'OPEN');
  const reviewsData = reviewsQuery.data;
  const reviews = reviewsData?.content ?? [];

  const handleCriterionSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!criterionPeriod) return;
    addCriterionMutation.mutate({
      periodId: criterionPeriod.id,
      payload: {
        ...criterionForm,
        description: criterionForm.description?.trim() || undefined,
      },
    });
  };

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Performance</h1>
          <p className="mt-1 text-sm text-slate-600">
            Review periods, criteria, self-assessments, manager evaluations, and approvals.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {canManage && (
            <button
              type="button"
              onClick={() => setPeriodModalOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              <Calendar className="h-4 w-4" />
              New Period
            </button>
          )}
          {canEvaluate && openPeriods.length > 0 && (
            <button
              type="button"
              onClick={() => {
                setReviewForm({ periodId: openPeriods[0].id, employeeId: 0, departmentId: 0 });
                setReviewModalOpen(true);
              }}
              className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              <Plus className="h-4 w-4" />
              New Review
            </button>
          )}
        </div>
      </div>

      {/* Review Periods */}
      <section className="space-y-3">
        <h2 className="text-base font-semibold text-slate-900">Review Periods</h2>
        {periodsQuery.isLoading ? (
          <div className="flex items-center justify-center rounded-xl border border-slate-200 bg-white py-10">
            <Loader2 className="h-5 w-5 animate-spin text-slate-400" />
          </div>
        ) : periods.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white py-10 text-center text-sm text-slate-500">
            No review periods configured.
          </div>
        ) : (
          <div className="grid gap-4 lg:grid-cols-2">
            {periods.map((p) => {
              const totalWeight = p.criteria.reduce((sum, c) => sum + Number(c.weightPercent), 0);
              return (
                <div
                  key={p.id}
                  className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
                >
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="flex items-center gap-2">
                        <h3 className="font-semibold text-slate-900">{p.name}</h3>
                        <StatusBadge status={p.status} />
                      </div>
                      <p className="mt-0.5 text-xs text-slate-500">
                        {p.startsOn} → {p.endsOn} · Weight total: {totalWeight.toFixed(2)}%
                      </p>
                    </div>
                    {canManage && (
                      <div className="flex gap-1.5">
                        {p.status === 'DRAFT' && (
                          <>
                            <button
                              type="button"
                              onClick={() => {
                                setCriterionForm({
                                  code: '',
                                  name: '',
                                  description: '',
                                  weightPercent: 25,
                                  sortOrder: p.criteria.length,
                                });
                                setCriterionPeriod(p);
                              }}
                              className="rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                            >
                              Add Criterion
                            </button>
                            <button
                              type="button"
                              onClick={() =>
                                setConfirmAction({
                                  kind: 'open',
                                  periodId: p.id,
                                  label: `Open "${p.name}"? Criteria weights must total 100.00%.`,
                                })
                              }
                              className="rounded-md bg-brand-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-brand-700"
                            >
                              Open
                            </button>
                          </>
                        )}
                        {p.status === 'OPEN' && (
                          <button
                            type="button"
                            onClick={() =>
                              setConfirmAction({
                                kind: 'close',
                                periodId: p.id,
                                label: `Close "${p.name}"? All reviews must be approved first.`,
                              })
                            }
                            className="rounded-md border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                          >
                            Close
                          </button>
                        )}
                      </div>
                    )}
                  </div>

                  {p.criteria.length > 0 && (
                    <ul className="mt-3 divide-y divide-slate-100 border-t border-slate-100 pt-2">
                      {p.criteria.map((c) => (
                        <li
                          key={c.id}
                          className="flex items-center justify-between py-1.5 text-xs"
                        >
                          <span className="text-slate-700">
                            <span className="font-mono text-slate-500">{c.code}</span> · {c.name}
                          </span>
                          <div className="flex items-center gap-2">
                            <span className="font-medium text-slate-900">{c.weightPercent}%</span>
                            {canManage && p.status === 'DRAFT' && (
                              <button
                                type="button"
                                onClick={() =>
                                  setConfirmAction({
                                    kind: 'deleteCriterion',
                                    periodId: p.id,
                                    criterionId: c.id,
                                    label: `Delete criterion "${c.name}"?`,
                                  })
                                }
                                className="text-slate-400 hover:text-red-600"
                                aria-label="Delete criterion"
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            )}
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Reviews Filter & Table */}
      <section className="space-y-3">
        <h2 className="text-base font-semibold text-slate-900">Performance Reviews</h2>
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
                placeholder="Search employee"
                className="w-full rounded-lg border border-slate-300 py-2 pr-3 pl-9 text-sm"
              />
            </div>
            <select
              value={periodFilter}
              onChange={(e) => {
                setPeriodFilter(e.target.value);
                setPage(0);
              }}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">All periods</option>
              {periods.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(0);
              }}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">All statuses</option>
              {PERFORMANCE_REVIEW_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s.replace(/_/g, ' ')}
                </option>
              ))}
            </select>
            <button
              type="submit"
              className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
            >
              Apply filters
            </button>
          </form>
        </div>

        <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
          {reviewsQuery.isLoading ? (
            <div className="flex items-center justify-center py-16">
              <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
            </div>
          ) : reviewsQuery.isError ? (
            <div className="p-8 text-center text-sm text-red-600">
              {reviewsQuery.error instanceof ApiError
                ? reviewsQuery.error.message
                : 'Failed to load reviews.'}
            </div>
          ) : reviews.length === 0 ? (
            <div className="py-16 text-center">
              <TrendingUp className="mx-auto h-8 w-8 text-slate-300" />
              <p className="mt-2 text-sm font-medium text-slate-700">No performance reviews found</p>
            </div>
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                    <tr>
                      <th className="px-4 py-3">Employee</th>
                      <th className="px-4 py-3">Period</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3">Evaluations</th>
                      <th className="px-4 py-3 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {reviews.map((r) => (
                      <tr key={r.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3">
                          <p className="font-medium text-slate-900">{r.employeeName}</p>
                          <p className="font-mono text-xs text-slate-500">{r.employeeNumber}</p>
                        </td>
                        <td className="px-4 py-3 text-slate-600">{r.periodName}</td>
                        <td className="px-4 py-3">
                          <StatusBadge status={r.status} />
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-600">
                          {r.evaluations.length === 0
                            ? 'None yet'
                            : r.evaluations
                                .map((e) => `${e.type}: ${e.overallScore}`)
                                .join(' · ')}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            to={`/performance/reviews/${r.id}`}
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
              {reviewsData && (
                <Pagination
                  page={reviewsData.number}
                  totalPages={reviewsData.totalPages}
                  totalElements={reviewsData.totalElements}
                  size={reviewsData.size}
                  onPageChange={setPage}
                />
              )}
            </>
          )}
        </div>
      </section>

      {/* Create Period Modal */}
      <Modal
        open={periodModalOpen}
        title="Create Review Period"
        onClose={() => setPeriodModalOpen(false)}
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            createPeriodMutation.mutate(periodForm);
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Period Name *</label>
            <input
              type="text"
              required
              maxLength={150}
              value={periodForm.name}
              onChange={(e) => setPeriodForm({ ...periodForm, name: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-medium text-slate-700">Starts On *</label>
              <input
                type="date"
                required
                value={periodForm.startsOn}
                onChange={(e) => setPeriodForm({ ...periodForm, startsOn: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Ends On *</label>
              <input
                type="date"
                required
                value={periodForm.endsOn}
                onChange={(e) => setPeriodForm({ ...periodForm, endsOn: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setPeriodModalOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createPeriodMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Create
            </button>
          </div>
        </form>
      </Modal>

      {/* Add Criterion Modal */}
      <Modal
        open={criterionPeriod !== null}
        title={`Add Criterion — ${criterionPeriod?.name ?? ''}`}
        onClose={() => setCriterionPeriod(null)}
      >
        <form onSubmit={handleCriterionSubmit} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-medium text-slate-700">Code *</label>
              <input
                type="text"
                required
                maxLength={50}
                value={criterionForm.code}
                onChange={(e) => setCriterionForm({ ...criterionForm, code: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Weight (%) *</label>
              <input
                type="number"
                required
                min={0.01}
                max={100}
                step={0.01}
                value={criterionForm.weightPercent}
                onChange={(e) =>
                  setCriterionForm({ ...criterionForm, weightPercent: Number(e.target.value) })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Name *</label>
            <input
              type="text"
              required
              maxLength={150}
              value={criterionForm.name}
              onChange={(e) => setCriterionForm({ ...criterionForm, name: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Description</label>
            <textarea
              rows={2}
              maxLength={1000}
              value={criterionForm.description ?? ''}
              onChange={(e) => setCriterionForm({ ...criterionForm, description: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setCriterionPeriod(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={addCriterionMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Add Criterion
            </button>
          </div>
        </form>
      </Modal>

      {/* Create Review Modal */}
      <Modal
        open={reviewModalOpen}
        title="Create Performance Review"
        onClose={() => setReviewModalOpen(false)}
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            createReviewMutation.mutate(reviewForm);
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Open Period *</label>
            <select
              required
              value={reviewForm.periodId || ''}
              onChange={(e) => setReviewForm({ ...reviewForm, periodId: Number(e.target.value) })}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              {openPeriods.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-medium text-slate-700">Employee ID *</label>
              <input
                type="number"
                required
                min={1}
                value={reviewForm.employeeId || ''}
                onChange={(e) =>
                  setReviewForm({ ...reviewForm, employeeId: Number(e.target.value) })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Department ID *</label>
              <input
                type="number"
                required
                min={1}
                value={reviewForm.departmentId || ''}
                onChange={(e) =>
                  setReviewForm({ ...reviewForm, departmentId: Number(e.target.value) })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setReviewModalOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createReviewMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Create Review
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={confirmAction !== null}
        title="Confirm Action"
        message={confirmAction?.label ?? ''}
        confirmLabel="Confirm"
        destructive={confirmAction?.kind === 'deleteCriterion'}
        loading={periodLifecycleMutation.isPending || deleteCriterionMutation.isPending}
        onCancel={() => setConfirmAction(null)}
        onConfirm={() => {
          if (!confirmAction) return;
          if (confirmAction.kind === 'deleteCriterion' && confirmAction.criterionId) {
            deleteCriterionMutation.mutate({
              periodId: confirmAction.periodId,
              criterionId: confirmAction.criterionId,
            });
          } else if (confirmAction.kind === 'open' || confirmAction.kind === 'close') {
            periodLifecycleMutation.mutate({
              kind: confirmAction.kind,
              periodId: confirmAction.periodId,
            });
          }
        }}
      />
    </div>
  );
}

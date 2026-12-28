import { useState, type FormEvent } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Loader2, ShieldCheck } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { Pagination } from '@/components/ui/Pagination';
import { Modal } from '@/components/ui/Modal';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 50;

/** Matches SecurityAuditController.View */
interface AuditEventView {
  id: number;
  actorAccountId: number | null;
  subjectAccountId: number | null;
  subjectEmployeeId: number | null;
  eventType: string;
  resourceType: string | null;
  resourceId: number | null;
  details: string | null;
  occurredAt: string;
}

export function AuditLogsPage() {
  const [page, setPage] = useState(0);
  const [eventTypeInput, setEventTypeInput] = useState('');
  const [resourceTypeInput, setResourceTypeInput] = useState('');
  const [actorIdInput, setActorIdInput] = useState('');
  const [fromInput, setFromInput] = useState('');
  const [toInput, setToInput] = useState('');

  const [filters, setFilters] = useState({
    eventType: '',
    resourceType: '',
    actorAccountId: '',
    from: '',
    to: '',
  });
  const [selectedEvent, setSelectedEvent] = useState<AuditEventView | null>(null);

  const params = new URLSearchParams({
    page: String(page),
    size: String(PAGE_SIZE),
  });
  if (filters.eventType) params.set('eventType', filters.eventType);
  if (filters.resourceType) params.set('resourceType', filters.resourceType);
  if (filters.actorAccountId) params.set('actorAccountId', filters.actorAccountId);
  if (filters.from) params.set('from', `${filters.from}:00`);
  if (filters.to) params.set('to', `${filters.to}:00`);

  const auditQuery = useQuery({
    queryKey: ['security', 'audit-events', page, filters],
    queryFn: () =>
      apiClient.get<PageResponse<AuditEventView>>(`/api/v1/security/audit-events?${params}`),
  });

  const handleApply = (e: FormEvent) => {
    e.preventDefault();
    setPage(0);
    setFilters({
      eventType: eventTypeInput.trim(),
      resourceType: resourceTypeInput.trim(),
      actorAccountId: actorIdInput.trim(),
      from: fromInput,
      to: toInput,
    });
  };

  const handleReset = () => {
    setEventTypeInput('');
    setResourceTypeInput('');
    setActorIdInput('');
    setFromInput('');
    setToInput('');
    setPage(0);
    setFilters({
      eventType: '',
      resourceType: '',
      actorAccountId: '',
      from: '',
      to: '',
    });
  };

  const data = auditQuery.data;
  const rows = data?.content ?? [];

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Security Audit Logs</h1>
        <p className="mt-1 text-sm text-slate-600">
          Read-only record of security and domain audit events.
        </p>
      </div>

      {/* Filters */}
      <form
        onSubmit={handleApply}
        className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-6"
      >
        <input
          type="text"
          maxLength={100}
          value={eventTypeInput}
          onChange={(e) => setEventTypeInput(e.target.value)}
          placeholder="Event type"
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <input
          type="text"
          maxLength={50}
          value={resourceTypeInput}
          onChange={(e) => setResourceTypeInput(e.target.value)}
          placeholder="Resource type"
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <input
          type="number"
          min={1}
          value={actorIdInput}
          onChange={(e) => setActorIdInput(e.target.value)}
          placeholder="Actor Account ID"
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />
        <input
          type="datetime-local"
          value={fromInput}
          onChange={(e) => setFromInput(e.target.value)}
          aria-label="From date and time"
          className="rounded-lg border border-slate-300 px-3 py-2 text-xs"
        />
        <input
          type="datetime-local"
          value={toInput}
          onChange={(e) => setToInput(e.target.value)}
          aria-label="To date and time"
          className="rounded-lg border border-slate-300 px-3 py-2 text-xs"
        />
        <div className="flex gap-2">
          <button
            type="submit"
            className="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            Filter
          </button>
          <button
            type="button"
            onClick={handleReset}
            className="rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            Clear
          </button>
        </div>
      </form>

      {/* Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {auditQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : auditQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {auditQuery.error instanceof ApiError
              ? auditQuery.error.message
              : 'Failed to load audit logs.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <ShieldCheck className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No audit events found</p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-3">Timestamp</th>
                    <th className="px-4 py-3">Event Type</th>
                    <th className="px-4 py-3">Actor</th>
                    <th className="px-4 py-3">Resource</th>
                    <th className="px-4 py-3">Details</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((ev) => (
                    <tr
                      key={ev.id}
                      onClick={() => setSelectedEvent(ev)}
                      className="cursor-pointer transition hover:bg-slate-50"
                    >
                      <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-600">
                        {new Date(ev.occurredAt).toLocaleString()}
                      </td>
                      <td className="px-4 py-3">
                        <span className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-xs font-medium text-slate-800">
                          {ev.eventType}
                        </span>
                      </td>
                      <td className="px-4 py-3 font-mono text-xs text-slate-600">
                        {ev.actorAccountId ? `Acc #${ev.actorAccountId}` : 'System'}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {ev.resourceType
                          ? `${ev.resourceType}${ev.resourceId ? ` #${ev.resourceId}` : ''}`
                          : '—'}
                      </td>
                      <td className="max-w-xs truncate px-4 py-3 text-xs text-slate-600">
                        {ev.details ?? '—'}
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

      {/* Event Details Modal */}
      <Modal
        open={selectedEvent !== null}
        title={`Audit Event #${selectedEvent?.id ?? ''}`}
        onClose={() => setSelectedEvent(null)}
      >
        {selectedEvent && (
          <dl className="space-y-3 text-sm">
            <div>
              <dt className="text-xs font-medium text-slate-500 uppercase">Event Type</dt>
              <dd className="mt-0.5 font-mono text-slate-900">{selectedEvent.eventType}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500 uppercase">Occurred At</dt>
              <dd className="mt-0.5 text-slate-900">
                {new Date(selectedEvent.occurredAt).toLocaleString()}
              </dd>
            </div>
            <div className="grid grid-cols-3 gap-3">
              <div>
                <dt className="text-xs font-medium text-slate-500 uppercase">Actor Acc</dt>
                <dd className="mt-0.5 font-mono text-xs text-slate-900">
                  {selectedEvent.actorAccountId ?? '—'}
                </dd>
              </div>
              <div>
                <dt className="text-xs font-medium text-slate-500 uppercase">Subject Acc</dt>
                <dd className="mt-0.5 font-mono text-xs text-slate-900">
                  {selectedEvent.subjectAccountId ?? '—'}
                </dd>
              </div>
              <div>
                <dt className="text-xs font-medium text-slate-500 uppercase">Subject Emp</dt>
                <dd className="mt-0.5 font-mono text-xs text-slate-900">
                  {selectedEvent.subjectEmployeeId ?? '—'}
                </dd>
              </div>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500 uppercase">Resource</dt>
              <dd className="mt-0.5 text-slate-900">
                {selectedEvent.resourceType
                  ? `${selectedEvent.resourceType}${
                      selectedEvent.resourceId ? ` #${selectedEvent.resourceId}` : ''
                    }`
                  : '—'}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500 uppercase">Details</dt>
              <dd className="mt-1 whitespace-pre-wrap break-words rounded-lg bg-slate-50 p-3 font-mono text-xs text-slate-800">
                {selectedEvent.details ?? 'No additional details.'}
              </dd>
            </div>
          </dl>
        )}
      </Modal>
    </div>
  );
}

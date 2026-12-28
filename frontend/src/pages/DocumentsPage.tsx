import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, FileText, Loader2, Search, Upload } from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { Pagination } from '@/components/ui/Pagination';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import {
  ALLOWED_EXTENSIONS,
  DOCUMENT_RESOURCE_TYPES,
  formatBytes,
  validateDocumentFile,
  type DocumentResourceType,
  type DocumentStatus,
  type DocumentView,
} from '@/types/documents';
import type { PageResponse } from '@/types/api';

const PAGE_SIZE = 20;

export function DocumentsPage() {
  const { hasPermission } = useAuth();
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const canUpload = hasPermission('DOCUMENT_UPLOAD');

  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<DocumentStatus>('ACTIVE');
  const [resourceTypeFilter, setResourceTypeFilter] = useState<DocumentResourceType | ''>('');
  const [resourceIdFilter, setResourceIdFilter] = useState('');
  const [page, setPage] = useState(0);

  const [uploadOpen, setUploadOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [uploadError, setUploadError] = useState<{ message: string; details?: string[] } | null>(
    null,
  );

  const params = new URLSearchParams({
    page: String(page),
    size: String(PAGE_SIZE),
    status: statusFilter,
  });
  if (search) params.set('search', search);
  if (resourceTypeFilter && resourceIdFilter.trim()) {
    params.set('resourceType', resourceTypeFilter);
    params.set('resourceId', resourceIdFilter.trim());
  }

  const documentsQuery = useQuery({
    queryKey: [
      'documents',
      { page, search, statusFilter, resourceTypeFilter, resourceIdFilter },
    ],
    queryFn: () => apiClient.get<PageResponse<DocumentView>>(`/api/v1/documents?${params}`),
  });

  const uploadMutation = useMutation({
    mutationFn: () => {
      const formData = new FormData();
      formData.append('title', title.trim());
      if (description.trim()) formData.append('description', description.trim());
      if (file) formData.append('file', file);
      return apiClient.post<DocumentView>('/api/v1/documents', formData);
    },
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['documents'] });
      pushToast({
        variant: 'success',
        title: 'Document uploaded',
        message: `${created.title} (v${created.currentVersion})`,
      });
      setUploadOpen(false);
      setTitle('');
      setDescription('');
      setFile(null);
      setUploadError(null);
    },
    onError: (err) => {
      if (err instanceof ApiError) {
        setUploadError({ message: err.message, details: err.details });
      } else {
        setUploadError({ message: 'Failed to upload document.' });
      }
    },
  });

  const handleUploadSubmit = (e: FormEvent) => {
    e.preventDefault();
    setUploadError(null);
    if (!title.trim()) {
      setUploadError({ message: 'Title is required.' });
      return;
    }
    if (!file) {
      setUploadError({ message: 'Please choose a file to upload.' });
      return;
    }
    const validationErr = validateDocumentFile(file);
    if (validationErr) {
      setUploadError({ message: validationErr });
      return;
    }
    uploadMutation.mutate();
  };

  const data = documentsQuery.data;
  const rows = data?.content ?? [];

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Documents</h1>
          <p className="mt-1 text-sm text-slate-600">
            Secure document repository with version history, resource linking, and sharing.
          </p>
        </div>
        {canUpload && (
          <button
            type="button"
            onClick={() => {
              setUploadError(null);
              setUploadOpen(true);
            }}
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700"
          >
            <Upload className="h-4 w-4" />
            Upload Document
          </button>
        )}
      </div>

      {/* Filters */}
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            setPage(0);
            setSearch(searchInput.trim());
          }}
          className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5"
        >
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search title or filename"
              className="w-full rounded-lg border border-slate-300 py-2 pr-3 pl-9 text-sm"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as DocumentStatus);
              setPage(0);
            }}
            aria-label="Filter by document status"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>
          <select
            value={resourceTypeFilter}
            onChange={(e) => {
              setResourceTypeFilter(e.target.value as DocumentResourceType | '');
              setPage(0);
            }}
            aria-label="Filter by linked resource type"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">All link types</option>
            {DOCUMENT_RESOURCE_TYPES.map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
          <div className="flex gap-2">
            {resourceTypeFilter && (
              <input
                type="number"
                min={1}
                value={resourceIdFilter}
                onChange={(e) => setResourceIdFilter(e.target.value)}
                placeholder="ID"
                className="w-20 rounded-lg border border-slate-300 px-2.5 py-2 text-sm"
              />
            )}
            <button
              type="submit"
              className="flex-1 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
            >
              Apply
            </button>
          </div>
        </form>
      </div>

      {/* Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {documentsQuery.isLoading ? (
          <div className="flex items-center justify-center py-16">
            <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
          </div>
        ) : documentsQuery.isError ? (
          <div className="p-8 text-center text-sm text-red-600">
            {documentsQuery.error instanceof ApiError
              ? documentsQuery.error.message
              : 'Failed to load documents.'}
          </div>
        ) : rows.length === 0 ? (
          <div className="py-16 text-center">
            <FileText className="mx-auto h-8 w-8 text-slate-300" />
            <p className="mt-2 text-sm font-medium text-slate-700">No documents found</p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-3">Title</th>
                    <th className="px-4 py-3">Filename</th>
                    <th className="px-4 py-3">Size</th>
                    <th className="px-4 py-3">Version</th>
                    <th className="px-4 py-3">Uploaded</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((doc) => (
                    <tr key={doc.id} className="transition hover:bg-slate-50">
                      <td className="px-4 py-3 font-medium text-slate-900">{doc.title}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">{doc.originalFilename}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">{formatBytes(doc.size)}</td>
                      <td className="px-4 py-3 font-mono text-xs text-slate-700">
                        v{doc.currentVersion}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {new Date(doc.uploadedAt).toLocaleDateString()}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={doc.status} />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/documents/${doc.id}`}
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

      {/* Upload Modal */}
      <Modal
        open={uploadOpen}
        title="Upload Document"
        onClose={() => setUploadOpen(false)}
      >
        <form onSubmit={handleUploadSubmit} className="space-y-4">
          {uploadError && (
            <div className="rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-800">
              <p className="font-medium">{uploadError.message}</p>
              {uploadError.details && (
                <ul className="mt-1 list-inside list-disc text-xs">
                  {uploadError.details.map((d) => (
                    <li key={d}>{d}</li>
                  ))}
                </ul>
              )}
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-slate-700">Title *</label>
            <input
              type="text"
              required
              maxLength={200}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Description</label>
            <textarea
              rows={2}
              maxLength={2000}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">
              File * ({ALLOWED_EXTENSIONS.join(', ')}, max 10 MB)
            </label>
            <input
              type="file"
              accept={ALLOWED_EXTENSIONS.join(',')}
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="mt-1 block w-full text-sm text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-brand-50 file:px-3 file:py-1.5 file:text-xs file:font-semibold file:text-brand-700 hover:file:bg-brand-100"
            />
            {file && (
              <p className="mt-1 text-xs text-slate-500">
                Selected: {file.name} ({formatBytes(file.size)})
              </p>
            )}
          </div>

          <div className="flex justify-end gap-2 border-t border-slate-100 pt-4">
            <button
              type="button"
              onClick={() => setUploadOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={uploadMutation.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              {uploadMutation.isPending && <Loader2 className="h-4 w-4 animate-spin" />}
              {uploadMutation.isPending ? 'Uploading...' : 'Upload'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

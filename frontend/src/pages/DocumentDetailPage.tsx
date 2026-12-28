import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  Download,
  Link2,
  Loader2,
  Pencil,
  Power,
  Share2,
  Trash2,
  Upload,
} from 'lucide-react';
import { apiClient, ApiError } from '@/lib/apiClient';
import { useToast } from '@/context/ToastContext';
import { StatusBadge } from '@/components/ui/StatusBadge';
import { Modal } from '@/components/ui/Modal';
import { ConfirmDialog } from '@/components/ui/ConfirmDialog';
import {
  ALLOWED_EXTENSIONS,
  DOCUMENT_PERMISSIONS,
  DOCUMENT_RESOURCE_TYPES,
  formatBytes,
  validateDocumentFile,
  type DocumentLinkView,
  type DocumentMetadataRequest,
  type DocumentPermission,
  type DocumentResourceType,
  type DocumentShareView,
  type DocumentVersionView,
  type DocumentView,
} from '@/types/documents';

export function DocumentDetailPage() {
  const { id } = useParams<{ id: string }>();
  const documentId = Number(id);
  const { pushToast } = useToast();
  const queryClient = useQueryClient();

  const [editOpen, setEditOpen] = useState(false);
  const [versionOpen, setVersionOpen] = useState(false);
  const [linkOpen, setLinkOpen] = useState(false);
  const [shareOpen, setShareOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);
  const [pendingUnlink, setPendingUnlink] = useState<DocumentLinkView | null>(null);
  const [pendingRevoke, setPendingRevoke] = useState<DocumentShareView | null>(null);

  const [editForm, setEditForm] = useState<DocumentMetadataRequest>({ title: '', description: '' });
  const [versionFile, setVersionFile] = useState<File | null>(null);
  const [linkType, setLinkType] = useState<DocumentResourceType>('PROJECT');
  const [linkId, setLinkId] = useState('');
  const [shareEmployeeId, setShareEmployeeId] = useState('');
  const [sharePermission, setSharePermission] = useState<DocumentPermission>('READ');
  const [downloadingVersion, setDownloadingVersion] = useState<number | null>(null);

  const docQuery = useQuery({
    queryKey: ['documents', documentId],
    queryFn: () => apiClient.get<DocumentView>(`/api/v1/documents/${documentId}`),
    enabled: Number.isFinite(documentId) && documentId > 0,
  });

  const versionsQuery = useQuery({
    queryKey: ['documents', documentId, 'versions'],
    queryFn: () => apiClient.get<DocumentVersionView[]>(`/api/v1/documents/${documentId}/versions`),
    enabled: Number.isFinite(documentId) && documentId > 0,
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['documents'] });
  };

  const handleDownload = async (version?: number, fallbackName?: string) => {
    const targetVersion = version ?? docQuery.data?.currentVersion ?? 0;
    setDownloadingVersion(targetVersion);
    try {
      const query = version ? `?version=${version}` : '';
      const { blob, filename } = await apiClient.downloadBlob(
        `/api/v1/documents/${documentId}/download${query}`,
      );
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = filename ?? fallbackName ?? `document-${documentId}`;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      pushToast({
        variant: 'error',
        title: 'Download failed',
        message: err instanceof ApiError ? err.message : 'Unable to download file.',
      });
    } finally {
      setDownloadingVersion(null);
    }
  };

  const updateMutation = useMutation({
    mutationFn: (payload: DocumentMetadataRequest) =>
      apiClient.put<DocumentView>(`/api/v1/documents/${documentId}`, payload),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Document updated' });
      setEditOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Update failed',
        message: err instanceof ApiError ? err.message : 'Unable to update document.',
      });
    },
  });

  const versionMutation = useMutation({
    mutationFn: (file: File) => {
      const formData = new FormData();
      formData.append('file', file);
      return apiClient.post<DocumentView>(`/api/v1/documents/${documentId}/versions`, formData);
    },
    onSuccess: (updated) => {
      invalidate();
      pushToast({
        variant: 'success',
        title: `Uploaded version v${updated.currentVersion}`,
      });
      setVersionOpen(false);
      setVersionFile(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Version upload failed',
        message: err instanceof ApiError ? err.message : 'Unable to upload version.',
      });
    },
  });

  const linkMutation = useMutation({
    mutationFn: () =>
      apiClient.put<DocumentView>(`/api/v1/documents/${documentId}/links`, {
        resourceType: linkType,
        resourceId: Number(linkId),
      }),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Resource linked' });
      setLinkOpen(false);
      setLinkId('');
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Link failed',
        message: err instanceof ApiError ? err.message : 'Unable to link resource.',
      });
    },
  });

  const unlinkMutation = useMutation({
    mutationFn: (link: DocumentLinkView) =>
      apiClient.delete<DocumentView>(
        `/api/v1/documents/${documentId}/links/${link.resourceType}/${link.resourceId}`,
      ),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Resource unlinked' });
      setPendingUnlink(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Unlink failed',
        message: err instanceof ApiError ? err.message : 'Unable to unlink resource.',
      });
    },
  });

  const shareMutation = useMutation({
    mutationFn: () =>
      apiClient.put<DocumentView>(`/api/v1/documents/${documentId}/shares`, {
        employeeId: Number(shareEmployeeId),
        permission: sharePermission,
      }),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Access granted' });
      setShareOpen(false);
      setShareEmployeeId('');
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Share failed',
        message: err instanceof ApiError ? err.message : 'Unable to share document.',
      });
    },
  });

  const revokeShareMutation = useMutation({
    mutationFn: (share: DocumentShareView) =>
      apiClient.delete<DocumentView>(
        `/api/v1/documents/${documentId}/shares/${share.employeeId}/${share.permission}`,
      ),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Share revoked' });
      setPendingRevoke(null);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Revoke failed',
        message: err instanceof ApiError ? err.message : 'Unable to revoke share.',
      });
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: () => apiClient.patch<DocumentView>(`/api/v1/documents/${documentId}/deactivate`),
    onSuccess: () => {
      invalidate();
      pushToast({ variant: 'success', title: 'Document deactivated' });
      setDeactivateOpen(false);
    },
    onError: (err) => {
      pushToast({
        variant: 'error',
        title: 'Deactivation failed',
        message: err instanceof ApiError ? err.message : 'Unable to deactivate document.',
      });
    },
  });

  if (docQuery.isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-6 w-6 animate-spin text-brand-600" />
      </div>
    );
  }

  if (docQuery.isError || !docQuery.data) {
    return (
      <div className="mx-auto max-w-3xl rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-red-600">
          {docQuery.error instanceof ApiError ? docQuery.error.message : 'Document not found.'}
        </p>
        <Link to="/documents" className="mt-4 inline-block text-sm font-medium text-brand-600">
          Back to documents
        </Link>
      </div>
    );
  }

  const doc = docQuery.data;
  const versions = versionsQuery.data ?? [];

  const handleVersionSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!versionFile) return;
    const err = validateDocumentFile(versionFile);
    if (err) {
      pushToast({ variant: 'error', title: 'Invalid file', message: err });
      return;
    }
    versionMutation.mutate(versionFile);
  };

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            to="/documents"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to documents
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">{doc.title}</h1>
            <StatusBadge status={doc.status} />
            <span className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-700">
              v{doc.currentVersion}
            </span>
          </div>
          <p className="mt-0.5 text-xs text-slate-500">
            {doc.originalFilename} · {formatBytes(doc.size)} · {doc.mediaType}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            disabled={downloadingVersion !== null}
            onClick={() => handleDownload(doc.currentVersion, doc.originalFilename)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-3 py-2 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
          >
            <Download className="h-3.5 w-3.5" />
            Download
          </button>
          {doc.status === 'ACTIVE' && (
            <>
              <button
                type="button"
                onClick={() => setVersionOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <Upload className="h-3.5 w-3.5" />
                New Version
              </button>
              <button
                type="button"
                onClick={() => {
                  setEditForm({ title: doc.title, description: doc.description ?? '' });
                  setEditOpen(true);
                }}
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

      {/* Description */}
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="text-sm font-semibold text-slate-900">Description</h2>
        <p className="mt-1.5 text-sm text-slate-600">
          {doc.description ?? 'No description provided.'}
        </p>
      </section>

      {/* Version History */}
      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="text-base font-semibold text-slate-900">Version History</h2>
        {versionsQuery.isLoading ? (
          <Loader2 className="mt-4 h-5 w-5 animate-spin text-slate-400" />
        ) : versions.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">No versions available.</p>
        ) : (
          <ul className="mt-4 divide-y divide-slate-100">
            {versions.map((v) => (
              <li
                key={v.version}
                className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm"
              >
                <div>
                  <p className="font-medium text-slate-900">
                    v{v.version} — {v.filename}
                  </p>
                  <p className="text-xs text-slate-500">
                    {formatBytes(v.size)} · {new Date(v.uploadedAt).toLocaleString()} · SHA-256:{' '}
                    <span className="font-mono">{v.sha256.slice(0, 12)}…</span>
                  </p>
                </div>
                <button
                  type="button"
                  disabled={downloadingVersion !== null}
                  onClick={() => handleDownload(v.version, v.filename)}
                  className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                >
                  <Download className="h-3.5 w-3.5" />
                  Download
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Links */}
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Link2 className="h-4 w-4 text-slate-500" />
              <h2 className="text-sm font-semibold text-slate-900">Linked Resources</h2>
            </div>
            {doc.status === 'ACTIVE' && (
              <button
                type="button"
                onClick={() => setLinkOpen(true)}
                className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                Add Link
              </button>
            )}
          </div>
          {doc.links.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No linked resources.</p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100">
              {doc.links.map((l) => (
                <li
                  key={`${l.resourceType}-${l.resourceId}`}
                  className="flex items-center justify-between py-2.5 text-sm"
                >
                  <span className="font-medium text-slate-800">
                    {l.resourceType} #{l.resourceId}
                  </span>
                  {doc.status === 'ACTIVE' && (
                    <button
                      type="button"
                      onClick={() => setPendingUnlink(l)}
                      className="text-slate-400 hover:text-red-600"
                      aria-label="Remove link"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>

        {/* Shares */}
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Share2 className="h-4 w-4 text-slate-500" />
              <h2 className="text-sm font-semibold text-slate-900">Shares</h2>
            </div>
            {doc.status === 'ACTIVE' && (
              <button
                type="button"
                onClick={() => setShareOpen(true)}
                className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                Share
              </button>
            )}
          </div>
          {doc.shares.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No shares visible or granted.</p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100">
              {doc.shares.map((s) => (
                <li
                  key={`${s.employeeId}-${s.permission}`}
                  className="flex items-center justify-between py-2.5 text-sm"
                >
                  <div>
                    <span className="font-medium text-slate-800">Employee #{s.employeeId}</span>
                    <span className="ml-2 rounded-full bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                      {s.permission}
                    </span>
                  </div>
                  {doc.status === 'ACTIVE' && (
                    <button
                      type="button"
                      onClick={() => setPendingRevoke(s)}
                      className="text-slate-400 hover:text-red-600"
                      aria-label="Revoke share"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {/* Edit Modal */}
      <Modal open={editOpen} title="Edit Metadata" onClose={() => setEditOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            updateMutation.mutate({
              title: editForm.title.trim(),
              description: editForm.description?.trim() || undefined,
            });
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Title *</label>
            <input
              type="text"
              required
              maxLength={200}
              value={editForm.title}
              onChange={(e) => setEditForm({ ...editForm, title: e.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Description</label>
            <textarea
              rows={3}
              maxLength={2000}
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
              Save
            </button>
          </div>
        </form>
      </Modal>

      {/* New Version Modal */}
      <Modal open={versionOpen} title="Upload New Version" onClose={() => setVersionOpen(false)}>
        <form onSubmit={handleVersionSubmit} className="space-y-4">
          <input
            type="file"
            accept={ALLOWED_EXTENSIONS.join(',')}
            onChange={(e) => setVersionFile(e.target.files?.[0] ?? null)}
            className="block w-full text-sm text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-brand-50 file:px-3 file:py-1.5 file:text-xs file:font-semibold file:text-brand-700"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setVersionOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={!versionFile || versionMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              {versionMutation.isPending ? 'Uploading...' : 'Upload Version'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Add Link Modal */}
      <Modal open={linkOpen} title="Link Resource" onClose={() => setLinkOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            linkMutation.mutate();
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Resource Type</label>
            <select
              value={linkType}
              onChange={(e) => setLinkType(e.target.value as DocumentResourceType)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              {DOCUMENT_RESOURCE_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Resource ID *</label>
            <input
              type="number"
              required
              min={1}
              value={linkId}
              onChange={(e) => setLinkId(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setLinkOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={linkMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Link
            </button>
          </div>
        </form>
      </Modal>

      {/* Share Modal */}
      <Modal open={shareOpen} title="Grant Document Access" onClose={() => setShareOpen(false)}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            shareMutation.mutate();
          }}
          className="space-y-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-700">Employee ID *</label>
            <input
              type="number"
              required
              min={1}
              value={shareEmployeeId}
              onChange={(e) => setShareEmployeeId(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">Permission</label>
            <select
              value={sharePermission}
              onChange={(e) => setSharePermission(e.target.value as DocumentPermission)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              {DOCUMENT_PERMISSIONS.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShareOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={shareMutation.isPending}
              className="rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              Grant Access
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={pendingUnlink !== null}
        title="Remove Link"
        message={`Unlink ${pendingUnlink?.resourceType} #${pendingUnlink?.resourceId} from this document?`}
        confirmLabel="Remove"
        destructive
        loading={unlinkMutation.isPending}
        onCancel={() => setPendingUnlink(null)}
        onConfirm={() => pendingUnlink && unlinkMutation.mutate(pendingUnlink)}
      />

      <ConfirmDialog
        open={pendingRevoke !== null}
        title="Revoke Share"
        message={`Revoke ${pendingRevoke?.permission} access from Employee #${pendingRevoke?.employeeId}?`}
        confirmLabel="Revoke"
        destructive
        loading={revokeShareMutation.isPending}
        onCancel={() => setPendingRevoke(null)}
        onConfirm={() => pendingRevoke && revokeShareMutation.mutate(pendingRevoke)}
      />

      <ConfirmDialog
        open={deactivateOpen}
        title="Deactivate Document"
        message={`Deactivate "${doc.title}"?`}
        confirmLabel="Deactivate"
        destructive
        loading={deactivateMutation.isPending}
        onCancel={() => setDeactivateOpen(false)}
        onConfirm={() => deactivateMutation.mutate()}
      />
    </div>
  );
}

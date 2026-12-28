export type DocumentStatus = 'ACTIVE' | 'INACTIVE';

export type DocumentPermission = 'READ' | 'UPDATE' | 'SHARE';
export const DOCUMENT_PERMISSIONS: DocumentPermission[] = ['READ', 'UPDATE', 'SHARE'];

export type DocumentResourceType = 'EMPLOYEE' | 'DEPARTMENT' | 'PROJECT' | 'TASK';
export const DOCUMENT_RESOURCE_TYPES: DocumentResourceType[] = [
  'EMPLOYEE',
  'DEPARTMENT',
  'PROJECT',
  'TASK',
];

/** Matches backend FileInfo validation rules in DocumentService.java */
export const ALLOWED_EXTENSIONS = ['.pdf', '.png', '.jpg', '.jpeg', '.txt'] as const;
export const MAX_DOCUMENT_SIZE_BYTES = 10 * 1024 * 1024; // 10 MiB

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function validateDocumentFile(file: File): string | null {
  if (file.size === 0) return 'File is empty.';
  if (file.size > MAX_DOCUMENT_SIZE_BYTES) {
    return `File exceeds the maximum allowed size of ${formatBytes(MAX_DOCUMENT_SIZE_BYTES)}.`;
  }
  const lower = file.name.toLowerCase();
  const allowed = ALLOWED_EXTENSIONS.some((ext) => lower.endsWith(ext));
  if (!allowed) {
    return `Unsupported file type. Allowed: ${ALLOWED_EXTENSIONS.join(', ')}`;
  }
  return null;
}

/** Matches DocumentService.LinkView */
export interface DocumentLinkView {
  resourceType: DocumentResourceType;
  resourceId: number;
}

/** Matches DocumentService.ShareView */
export interface DocumentShareView {
  employeeId: number;
  permission: DocumentPermission;
  grantedByAccountId: number;
  grantedAt: string;
}

/** Matches DocumentService.View */
export interface DocumentView {
  id: number;
  title: string;
  description: string | null;
  originalFilename: string;
  mediaType: string;
  size: number;
  uploadedByAccountId: number;
  ownerEmployeeId: number | null;
  uploadedAt: string;
  currentVersion: number;
  status: DocumentStatus;
  links: DocumentLinkView[];
  shares: DocumentShareView[];
}

/** Matches DocumentService.VersionView */
export interface DocumentVersionView {
  version: number;
  filename: string;
  mediaType: string;
  size: number;
  sha256: string;
  uploadedByAccountId: number;
  uploadedAt: string;
}

export interface DocumentMetadataRequest {
  title: string;
  description?: string;
}

export interface DocumentLinkRequest {
  resourceType: DocumentResourceType;
  resourceId: number;
}

export interface DocumentShareRequest {
  employeeId: number;
  permission: DocumentPermission;
}

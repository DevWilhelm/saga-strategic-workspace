// Documents module (SPEC.md, section 11). Mirrors /api/documents.

export const DOCUMENT_FILE_TYPES = ['PDF', 'WORD', 'EXCEL', 'POWERPOINT', 'IMAGE', 'TEXT', 'ZIP'] as const;
export type DocumentFileType = (typeof DOCUMENT_FILE_TYPES)[number];

export type DocumentVisibility = 'EVERYONE' | 'ONLY_ME';

export interface CompanyDocument {
  id: string;
  title: string;
  description: string | null;
  project: string | null;
  tags: string[];
  visibility: DocumentVisibility;
  fileName: string;
  contentType: string;
  fileType: DocumentFileType;
  fileSize: number;
  uploadedById: string;
  uploadedByName: string;
  createdAt: string;
  updatedAt: string;
  fileUpdatedAt: string;
  /** The signed-in person uploaded it, or is a Super Admin. */
  canEdit: boolean;
  /** PDF or image: opens in the browser. */
  previewable: boolean;
}

export interface DocumentDetails {
  title: string;
  description: string;
  project: string;
  tags: string[];
  visibility: DocumentVisibility;
}

export type DocumentSort = 'createdAt,desc' | 'createdAt,asc' | 'title,asc' | 'title,desc' | 'size,desc' | 'size,asc';

export interface DocumentSearch {
  q?: string;
  project?: string;
  tag?: string;
  type?: DocumentFileType;
  uploadedBy?: string;
  mine?: boolean;
  page: number;
  size: number;
  sort: DocumentSort;
}

/** Accepted extensions (E5), for the file picker. The server checks again. */
export const DOCUMENT_ACCEPT = '.pdf,.doc,.docx,.xls,.xlsx,.csv,.ppt,.pptx,.png,.jpg,.jpeg,.gif,.webp,.txt,.zip';
export const DOCUMENT_MAX_BYTES = 50 * 1024 * 1024;

import type { PageResponse } from './common';

export interface FileAsset {
  id: string;
  fileName: string;
  fileUrl: string;
  downloadUrl: string;
  fileSize: number;
  formattedSize: string;
  contentType: string;
  userId: string;
  uploadedBy: string;
  uploadedByEmail: string | null;
  uploadedByAvatar: string | null;
  accountId?: string | null;
  accountName?: string | null;
  contactId?: string | null;
  contactName?: string | null;
  createdAt: string;
  updatedAt: string;
}

export type PaginatedFilesResponse = PageResponse<FileAsset>;

// GET /api/files query. q matches file name, account, contact and uploader
// name/email; the rest narrow the list (docs/files-filter-api.md).
export interface FileListParams {
  q?: string;
  userId?: string; // uploader
  accountId?: string;
  linked?: boolean; // false: files with no account
  minSize?: number; // bytes, inclusive
  maxSize?: number; // bytes, exclusive
  modifiedFrom?: string; // YYYY-MM-DD, inclusive
  page?: number;
  size?: number;
}

export interface UpdateFileNameDTO {
  fileName: string;
}

export interface UploadFileInput {
  file: File;
  accountId?: string | null;
  contactId?: string | null;
}

export interface UploadMultipleFilesInput {
  files: File[];
  accountId?: string | null;
  contactId?: string | null;
}


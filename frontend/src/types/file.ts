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
  createdAt: string;
  updatedAt: string;
}

export type PaginatedFilesResponse = PageResponse<FileAsset>;

export interface UpdateFileNameDTO {
  fileName: string;
}


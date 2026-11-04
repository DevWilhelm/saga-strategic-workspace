import { apiClient } from './client';
import type { FileAsset, PaginatedFilesResponse, UpdateFileNameDTO } from '../types/file';

export const filesApi = {
  // 1. Upload single file
  uploadFile: async (file: File): Promise<FileAsset> => {
    const formData = new FormData();
    formData.append('file', file);

    const response = await apiClient.post<FileAsset>('/files/upload', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  },

  // 2. Upload multiple files
  uploadMultipleFiles: async (files: File[]): Promise<FileAsset[]> => {
    const formData = new FormData();
    files.forEach((f) => formData.append('files', f));

    const response = await apiClient.post<FileAsset[]>('/files/upload-multiple', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  },

  // 3. List all files (with search and pagination)
  getFiles: async (params?: { q?: string; userId?: string; page?: number; size?: number }): Promise<PaginatedFilesResponse> => {
    const searchParams = new URLSearchParams();
    if (params?.q) searchParams.set('q', params.q);
    if (params?.userId) searchParams.set('userId', params.userId);
    if (params?.page !== undefined) searchParams.set('page', String(params.page));
    if (params?.size !== undefined) searchParams.set('size', String(params.size));

    const response = await apiClient.get<any>('/files', { params: searchParams });
    const data = response.data;
    if (data && typeof data === 'object' && Array.isArray(data.content)) {
      return {
        content: data.content,
        page: data.page !== undefined ? data.page : (data.number !== undefined ? data.number : 0),
        size: data.size !== undefined ? data.size : 20,
        totalElements: data.totalElements !== undefined ? data.totalElements : data.content.length,
        totalPages: data.totalPages !== undefined ? data.totalPages : 1,
      };
    }
    return data;
  },

  // 4. Get current user's files
  getMyFiles: async (): Promise<FileAsset[]> => {
    const response = await apiClient.get<FileAsset[]>('/files/my');
    return response.data;
  },

  // 5. Get file by id
  getFileById: async (id: string): Promise<FileAsset> => {
    const response = await apiClient.get<FileAsset>(`/files/${id}`);
    return response.data;
  },

  // 6. Rename file
  renameFile: async (id: string, payload: UpdateFileNameDTO): Promise<FileAsset> => {
    const response = await apiClient.patch<FileAsset>(`/files/${id}`, payload);
    return response.data;
  },

  // 7. Delete file
  deleteFile: async (id: string): Promise<void> => {
    await apiClient.delete(`/files/${id}`);
  },
};


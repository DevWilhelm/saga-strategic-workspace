import { apiClient } from './client';
import type {
  FileAsset,
  FileListParams,
  PaginatedFilesResponse,
  UpdateFileNameDTO,
  UploadFileInput,
  UploadMultipleFilesInput,
} from '../types/file';

export const filesApi = {
  // 1. Upload single file
  uploadFile: async (payload: UploadFileInput | File): Promise<FileAsset> => {
    const formData = new FormData();
    if (payload instanceof File) {
      formData.append('file', payload);
    } else {
      formData.append('file', payload.file);
      if (payload.accountId) formData.append('accountId', payload.accountId);
      if (payload.contactId) formData.append('contactId', payload.contactId);
    }

    const response = await apiClient.post<FileAsset>('/files/upload', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  },

  // 2. Upload multiple files
  uploadMultipleFiles: async (payload: UploadMultipleFilesInput | File[]): Promise<FileAsset[]> => {
    const formData = new FormData();
    if (Array.isArray(payload)) {
      payload.forEach((f) => formData.append('files', f));
    } else {
      payload.files.forEach((f) => formData.append('files', f));
      if (payload.accountId) formData.append('accountId', payload.accountId);
      if (payload.contactId) formData.append('contactId', payload.contactId);
    }

    const response = await apiClient.post<FileAsset[]>('/files/upload-multiple', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  },

  // 3. List all files (with search and pagination)
  getFiles: async (params?: FileListParams): Promise<PaginatedFilesResponse> => {
    const searchParams = new URLSearchParams();
    if (params?.q) searchParams.set('q', params.q);
    if (params?.userId) searchParams.set('userId', params.userId);
    if (params?.accountId) searchParams.set('accountId', params.accountId);
    if (params?.linked !== undefined) searchParams.set('linked', String(params.linked));
    if (params?.minSize !== undefined) searchParams.set('minSize', String(params.minSize));
    if (params?.maxSize !== undefined) searchParams.set('maxSize', String(params.maxSize));
    if (params?.modifiedFrom) searchParams.set('modifiedFrom', params.modifiedFrom);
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


import { apiClient, EXPORT_TIMEOUT_MS } from './client';
import type { PageResponse } from '../types/common';
import type { CompanyDocument, DocumentDetails, DocumentSearch } from '../types/document';

// Documents module (SPEC.md, section 11), all under /api/documents.
export const documentsApi = {
  search: async (s: DocumentSearch): Promise<PageResponse<CompanyDocument>> => {
    const params: Record<string, string> = { page: String(s.page), size: String(s.size), sort: s.sort };
    if (s.q?.trim()) params.q = s.q.trim();
    if (s.project) params.project = s.project;
    if (s.tag) params.tag = s.tag;
    if (s.type) params.type = s.type;
    if (s.uploadedBy) params.uploadedBy = s.uploadedBy;
    if (s.mine) params.mine = 'true';
    const response = await apiClient.get<PageResponse<CompanyDocument>>('/documents', { params });
    return response.data;
  },

  upload: async (file: File, d: DocumentDetails): Promise<CompanyDocument> => {
    const form = new FormData();
    form.append('file', file);
    if (d.title.trim()) form.append('title', d.title.trim());
    if (d.description.trim()) form.append('description', d.description.trim());
    if (d.project.trim()) form.append('project', d.project.trim());
    d.tags.forEach((t) => form.append('tags', t));
    form.append('visibility', d.visibility);
    const response = await apiClient.post<CompanyDocument>('/documents', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: EXPORT_TIMEOUT_MS,
    });
    return response.data;
  },

  updateDetails: async (id: string, d: DocumentDetails): Promise<CompanyDocument> => {
    const response = await apiClient.patch<CompanyDocument>(`/documents/${id}`, {
      title: d.title.trim(),
      description: d.description.trim(),
      project: d.project.trim(),
      tags: d.tags,
      visibility: d.visibility,
    });
    return response.data;
  },

  replaceFile: async (id: string, file: File): Promise<CompanyDocument> => {
    const form = new FormData();
    form.append('file', file);
    const response = await apiClient.put<CompanyDocument>(`/documents/${id}/file`, form, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: EXPORT_TIMEOUT_MS,
    });
    return response.data;
  },

  remove: async (id: string): Promise<void> => {
    await apiClient.delete(`/documents/${id}`);
  },

  // Both need the sign-in token, so a plain link can't open them; the file comes back as a Blob.
  getBlob: async (id: string, disposition: 'view' | 'download'): Promise<Blob> => {
    const response = await apiClient.get<Blob>(`/documents/${id}/${disposition}`, {
      responseType: 'blob',
      timeout: EXPORT_TIMEOUT_MS,
    });
    return response.data;
  },

  projects: async (): Promise<string[]> => (await apiClient.get<string[]>('/documents/projects')).data,
  tags: async (): Promise<string[]> => (await apiClient.get<string[]>('/documents/tags')).data,
  storage: async (): Promise<{ documents: number; totalBytes: number }> =>
    (await apiClient.get<{ documents: number; totalBytes: number }>('/documents/storage')).data,
};

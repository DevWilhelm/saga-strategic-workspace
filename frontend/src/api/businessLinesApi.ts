import { apiClient } from './client';
import type {
  BusinessLine,
  BusinessLineListItem,
  BusinessLineOption,
  CreateBusinessLineDTO,
  UpdateBusinessLineDTO,
  BusinessLineFilters,
  PaginatedBusinessLinesResponse,
} from '../features/business-lines/types';

export const businessLinesApi = {
  // 1. GET /api/business-lines (Paginated list, search, filters, sort)
  getBusinessLines: async (
    filters: BusinessLineFilters = {}
  ): Promise<PaginatedBusinessLinesResponse> => {
    const params = new URLSearchParams();
    if (filters.q) params.set('q', filters.q);
    if (filters.status) params.set('status', filters.status);
    if (filters.hasDealSide) params.set('hasDealSide', filters.hasDealSide);
    if (filters.page !== undefined) params.set('page', String(filters.page));
    if (filters.size !== undefined) params.set('size', String(filters.size));
    if (filters.sort) params.set('sort', filters.sort);

    const response = await apiClient.get<PaginatedBusinessLinesResponse>('/business-lines', {
      params,
    });
    return response.data;
  },

  // 2. GET /api/business-lines/options (Active options for dropdowns)
  getBusinessLineOptions: async (): Promise<BusinessLineOption[]> => {
    const response = await apiClient.get<BusinessLineOption[]>('/business-lines/options');
    return response.data;
  },

  // 3. GET /api/business-lines/:id
  getBusinessLineById: async (id: string): Promise<BusinessLineListItem> => {
    const response = await apiClient.get<BusinessLineListItem>(`/business-lines/${id}`);
    return response.data;
  },

  // 4. POST /api/business-lines
  createBusinessLine: async (payload: CreateBusinessLineDTO): Promise<BusinessLine> => {
    const response = await apiClient.post<BusinessLine>('/business-lines', payload);
    return response.data;
  },

  // 5. PUT /api/business-lines/:id
  updateBusinessLine: async (
    id: string,
    payload: UpdateBusinessLineDTO
  ): Promise<BusinessLine> => {
    const response = await apiClient.put<BusinessLine>(`/business-lines/${id}`, payload);
    return response.data;
  },

  // DELETE /api/business-lines/:id (businessLine.delete; 409 while active or in use)
  deleteBusinessLine: async (id: string): Promise<void> => {
    await apiClient.delete(`/business-lines/${id}`);
  },

  // 6. PATCH /api/business-lines/:id/status
  toggleBusinessLineStatus: async (id: string): Promise<BusinessLine> => {
    const response = await apiClient.patch<BusinessLine>(`/business-lines/${id}/status`);
    return response.data;
  },
};

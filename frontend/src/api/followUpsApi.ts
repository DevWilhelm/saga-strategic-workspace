import { apiClient } from './client';
import type { PageResponse } from '../types/common';
import type { ContactOption, FollowUpCounts, FollowUpListParams, FollowUpRecord } from '../types/followUp';

// Read-only views across all contacts for the Follow-ups page. Creating,
// editing, deleting and marking follow-ups done use the shared endpoints in
// contactsApi (POST /contacts/:id/follow-ups, PUT /follow-ups/:id,
// DELETE /follow-ups/:id, PATCH /follow-ups/:id/done).
export const followUpsApi = {
  // GET /api/follow-ups?q=&state=overdue|today|week|upcoming|done&ownerId=me|<id>&page=&size=&sort=dueDate,asc
  getFollowUps: async ({ q, state, ownerId, page, size, sort }: FollowUpListParams): Promise<PageResponse<FollowUpRecord>> => {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (q?.trim()) params.set('q', q.trim());
    if (state) params.set('state', state);
    if (ownerId) params.set('ownerId', ownerId);
    if (sort) params.set('sort', `${sort.field},${sort.direction}`);
    const response = await apiClient.get<PageResponse<FollowUpRecord>>('/follow-ups', { params });
    return response.data;
  },

  // GET /api/follow-ups/counts?ownerId= (numbers for the tabs)
  getFollowUpCounts: async (ownerId?: string): Promise<FollowUpCounts> => {
    const response = await apiClient.get<FollowUpCounts>('/follow-ups/counts', {
      params: ownerId ? { ownerId } : undefined,
    });
    return response.data;
  },

  // GET /api/contacts/options (open contacts with their owner, for the follow-up form)
  getContactOptions: async (): Promise<ContactOption[]> => {
    const response = await apiClient.get<ContactOption[]>('/contacts/options');
    return response.data;
  },
};

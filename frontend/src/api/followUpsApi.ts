import { apiClient } from './client';
import { contactsApi } from './contactsApi';
import type { PageResponse } from '../types/common';
import type { CreateFollowUpDTO, FollowUp, MarkFollowUpDoneDTO, UpdateFollowUpDTO } from '../types/contact';
import type { ContactOption, FollowUpCounts, FollowUpListParams, FollowUpRecord } from '../types/followUp';

// Follow-ups API for both cross-contact views and CRUD operations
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

  // GET /api/follow-ups/:id
  getFollowUpById: async (id: string): Promise<FollowUpRecord> => {
    const response = await apiClient.get<FollowUpRecord>(`/follow-ups/${id}`);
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

  // POST /api/contacts/:id/follow-ups (or /api/follow-ups)
  createFollowUp: async (contactId: string, payload: CreateFollowUpDTO): Promise<FollowUp> => {
    return contactsApi.createFollowUp(contactId, payload);
  },

  // PUT /api/follow-ups/:id
  updateFollowUp: async (id: string, payload: UpdateFollowUpDTO): Promise<FollowUp> => {
    return contactsApi.updateFollowUp(id, payload);
  },

  // DELETE /api/follow-ups/:id
  deleteFollowUp: async (id: string): Promise<void> => {
    return contactsApi.deleteFollowUp(id);
  },

  // PATCH /api/follow-ups/:id/done
  markFollowUpDone: async (id: string, payload: MarkFollowUpDoneDTO): Promise<FollowUp> => {
    return contactsApi.markFollowUpDone(id, payload);
  },
};

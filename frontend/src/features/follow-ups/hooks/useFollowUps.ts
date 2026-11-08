import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { followUpsApi } from '../../../api/followUpsApi';
import { contactsApi } from '../../../api/contactsApi';
import type { PageResponse } from '../../../types/common';
import type { CreateFollowUpDTO, FollowUp, MarkFollowUpDoneDTO, UpdateFollowUpDTO } from '../../../types/contact';
import type { ContactOption, FollowUpCounts, FollowUpListParams, FollowUpRecord } from '../../../types/followUp';

export const followUpKeys = {
  all: ['follow-ups'] as const,
  list: (params: FollowUpListParams) => ['follow-ups', 'list', params] as const,
  counts: (ownerId?: string) => ['follow-ups', 'counts', ownerId ?? 'everyone'] as const,
  contactOptions: ['follow-ups', 'contact-options'] as const,
};

// staleTime 0: the contact page's Follow-ups tab changes the same data, so
// refetch whenever this page is opened.
export const useFollowUps = (params: FollowUpListParams) =>
  useQuery<PageResponse<FollowUpRecord>, Error>({
    queryKey: followUpKeys.list(params),
    queryFn: () => followUpsApi.getFollowUps(params),
    placeholderData: keepPreviousData,
    staleTime: 0,
  });

export const useFollowUpCounts = (ownerId?: string) =>
  useQuery<FollowUpCounts, Error>({
    queryKey: followUpKeys.counts(ownerId),
    queryFn: () => followUpsApi.getFollowUpCounts(ownerId),
    staleTime: 0,
  });

export const useContactOptions = () =>
  useQuery<ContactOption[], Error>({
    queryKey: followUpKeys.contactOptions,
    queryFn: followUpsApi.getContactOptions,
    staleTime: 60 * 1000,
  });

// After any change: refresh this page, the contact pages (Follow-ups tab,
// next follow-up date) and the Accounts pages (next follow-up, "Next action").
// ['follow-ups'] also covers Bside's per-contact key ['follow-ups', contactId].
const useInvalidateFollowUpData = () => {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: followUpKeys.all }),
      queryClient.invalidateQueries({ queryKey: ['contacts'] }),
      queryClient.invalidateQueries({ queryKey: ['accounts'] }),
    ]);
};

// Create (POST /contacts/:id/follow-ups) or update (PUT /follow-ups/:id),
// the same endpoints the contact page uses.
export const useSaveFollowUp = () => {
  const invalidate = useInvalidateFollowUpData();
  return useMutation<FollowUp, Error, { id?: string; contactId: string; input: CreateFollowUpDTO | UpdateFollowUpDTO }>({
    mutationFn: ({ id, contactId, input }) =>
      id ? contactsApi.updateFollowUp(id, input) : contactsApi.createFollowUp(contactId, input as CreateFollowUpDTO),
    onSuccess: invalidate,
  });
};

// DELETE /follow-ups/:id, the same endpoint the contact page uses.
export const useDeleteFollowUpRecord = () => {
  const invalidate = useInvalidateFollowUpData();
  return useMutation<void, Error, string>({
    mutationFn: (id) => contactsApi.deleteFollowUp(id),
    onSuccess: invalidate,
  });
};

// PATCH /follow-ups/:id/done with a result note and, optionally, the next follow-up.
export const useMarkFollowUpDone = () => {
  const invalidate = useInvalidateFollowUpData();
  return useMutation<FollowUp, Error, { id: string; input: MarkFollowUpDoneDTO }>({
    mutationFn: ({ id, input }) => contactsApi.markFollowUpDone(id, input),
    onSuccess: invalidate,
  });
};

// DELETE /follow-ups/:id
export const useDeleteFollowUp = () => {
  const invalidate = useInvalidateFollowUpData();
  return useMutation<void, Error, string>({
    mutationFn: (id) => contactsApi.deleteFollowUp(id),
    onSuccess: invalidate,
  });
};

import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { businessLinesApi } from '../../../api/businessLinesApi';
import type {
  BusinessLineFilters,
  PaginatedBusinessLinesResponse,
  BusinessLineListItem,
  CreateBusinessLineDTO,
  UpdateBusinessLineDTO,
} from '../types';
import { BUSINESS_LINE_OPTIONS_QUERY_KEY } from './useBusinessLineOptions';

export const BUSINESS_LINES_QUERY_KEY = ['businessLines'] as const;

export function useBusinessLines(filters: BusinessLineFilters = {}) {
  return useQuery<PaginatedBusinessLinesResponse>({
    queryKey: [...BUSINESS_LINES_QUERY_KEY, filters],
    queryFn: () => businessLinesApi.getBusinessLines(filters),
  });
}

export function useBusinessLine(id?: string) {
  return useQuery<BusinessLineListItem>({
    queryKey: [...BUSINESS_LINES_QUERY_KEY, 'detail', id],
    queryFn: () => businessLinesApi.getBusinessLineById(id!),
    enabled: Boolean(id),
  });
}

export function useCreateBusinessLine() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: CreateBusinessLineDTO) => businessLinesApi.createBusinessLine(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINES_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINE_OPTIONS_QUERY_KEY });
    },
  });
}

export function useUpdateBusinessLine() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: UpdateBusinessLineDTO }) =>
      businessLinesApi.updateBusinessLine(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINES_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINE_OPTIONS_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
    },
  });
}

export function useDeleteBusinessLine() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (id: string) => businessLinesApi.deleteBusinessLine(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINES_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINE_OPTIONS_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
    },
  });
}

export function useToggleBusinessLineStatus() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (id: string) => businessLinesApi.toggleBusinessLineStatus(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINES_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: BUSINESS_LINE_OPTIONS_QUERY_KEY });
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
    },
  });
}

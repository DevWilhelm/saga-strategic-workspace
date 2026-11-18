import { useQuery } from '@tanstack/react-query';
import { businessLinesApi } from '../../../api/businessLinesApi';
import type { BusinessLineOption } from '../types';

export const BUSINESS_LINE_OPTIONS_QUERY_KEY = ['businessLines', 'options'] as const;

export function useBusinessLineOptions() {
  return useQuery<BusinessLineOption[]>({
    queryKey: BUSINESS_LINE_OPTIONS_QUERY_KEY,
    queryFn: () => businessLinesApi.getBusinessLineOptions(),
    staleTime: 5 * 60 * 1000, // Cache for 5 minutes
  });
}

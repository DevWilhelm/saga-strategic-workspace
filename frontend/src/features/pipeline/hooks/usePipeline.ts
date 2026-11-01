import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { opportunitiesApi } from '../../../api/opportunitiesApi';
import type { PageResponse } from '../../../types/common';
import type {
  ChangeStageDTO,
  CreateOpportunityDTO,
  ExchangeRate,
  Opportunity,
  OpportunityFilters,
  OpportunityListParams,
  PipelineBoard,
  PipelineSummary,
  StageHistoryEntry,
  UpdateOpportunityDTO,
} from '../../../types/opportunity';

export const pipelineKeys = {
  all: ['pipeline'] as const,
  board: (filters: OpportunityFilters) => ['pipeline', 'board', filters] as const,
  summary: (filters: OpportunityFilters) => ['pipeline', 'summary', filters] as const,
  list: (params: OpportunityListParams) => ['pipeline', 'list', params] as const,
  history: (id: string) => ['pipeline', 'history', id] as const,
  exchangeRate: ['pipeline', 'exchange-rate'] as const,
};

export const usePipelineBoard = (filters: OpportunityFilters) =>
  useQuery<PipelineBoard, Error>({
    queryKey: pipelineKeys.board(filters),
    queryFn: () => opportunitiesApi.getBoard(filters),
    placeholderData: keepPreviousData,
    staleTime: 0,
  });

export const usePipelineSummary = (filters: OpportunityFilters) =>
  useQuery<PipelineSummary, Error>({
    queryKey: pipelineKeys.summary(filters),
    queryFn: () => opportunitiesApi.getSummary(filters),
    placeholderData: keepPreviousData,
    staleTime: 0,
  });

// enabled: false while a filter it needs (e.g. contactId) isn't known yet.
export const useOpportunities = (params: OpportunityListParams, enabled = true) =>
  useQuery<PageResponse<Opportunity>, Error>({
    queryKey: pipelineKeys.list(params),
    queryFn: () => opportunitiesApi.getOpportunities(params),
    placeholderData: keepPreviousData,
    staleTime: 0,
    enabled,
  });

export const useStageHistory = (id: string | undefined) =>
  useQuery<StageHistoryEntry[], Error>({
    queryKey: pipelineKeys.history(id ?? ''),
    queryFn: () => opportunitiesApi.getHistory(id as string),
    enabled: Boolean(id),
  });

export const useExchangeRate = () =>
  useQuery<ExchangeRate, Error>({
    queryKey: pipelineKeys.exchangeRate,
    queryFn: opportunitiesApi.getExchangeRate,
    staleTime: 5 * 60 * 1000,
  });

// After any change: refresh the board, summary, lists and history, plus the
// account and contact pages (a new deal sets the account's stage).
const useInvalidatePipelineData = () => {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: pipelineKeys.all }),
      queryClient.invalidateQueries({ queryKey: ['accounts'] }),
      queryClient.invalidateQueries({ queryKey: ['contacts'] }),
    ]);
};

export const useCreateOpportunity = () => {
  const invalidate = useInvalidatePipelineData();
  return useMutation<Opportunity, Error, CreateOpportunityDTO>({
    mutationFn: opportunitiesApi.createOpportunity,
    onSuccess: invalidate,
  });
};

export const useUpdateOpportunity = () => {
  const invalidate = useInvalidatePipelineData();
  return useMutation<Opportunity, Error, { id: string; input: UpdateOpportunityDTO }>({
    mutationFn: ({ id, input }) => opportunitiesApi.updateOpportunity(id, input),
    onSuccess: invalidate,
  });
};

export const useChangeStage = () => {
  const invalidate = useInvalidatePipelineData();
  return useMutation<Opportunity, Error, { id: string; input: ChangeStageDTO }>({
    mutationFn: ({ id, input }) => opportunitiesApi.changeStage(id, input),
    onSuccess: invalidate,
  });
};

// A new rate changes every THB total, so refresh the whole pipeline.
export const useSetExchangeRate = () => {
  const invalidate = useInvalidatePipelineData();
  return useMutation<ExchangeRate, Error, number>({
    mutationFn: opportunitiesApi.setExchangeRate,
    onSuccess: invalidate,
  });
};

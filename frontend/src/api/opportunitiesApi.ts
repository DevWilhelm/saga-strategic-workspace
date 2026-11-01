import { apiClient } from './client';
import type { PageResponse } from '../types/common';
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
} from '../types/opportunity';

// Pipeline deals and the USD→THB rate (docs/pipeline-api-contract.md).

const filterParams = (filters: OpportunityFilters & { closedWithinDays?: number }) => {
  const params = new URLSearchParams();
  if (filters.q?.trim()) params.set('q', filters.q.trim());
  if (filters.ownerId) params.set('ownerId', filters.ownerId);
  if (filters.businessLineId) params.set('businessLineId', filters.businessLineId);
  if (filters.serviceId) params.set('serviceId', filters.serviceId);
  if (filters.accountId) params.set('accountId', filters.accountId);
  if (filters.contactId) params.set('contactId', filters.contactId);
  if (filters.closedWithinDays) params.set('closedWithinDays', String(filters.closedWithinDays));
  return params;
};

export const opportunitiesApi = {
  // GET /api/opportunities?q=&stage=&ownerId=&businessLineId=&serviceId=&accountId=&contactId=&closedWithinDays=&page=&size=&sort=
  getOpportunities: async ({ stage, page, size, sort, ...filters }: OpportunityListParams): Promise<PageResponse<Opportunity>> => {
    const params = filterParams(filters);
    params.set('page', String(page));
    params.set('size', String(size));
    if (stage) params.set('stage', stage);
    if (sort) params.set('sort', `${sort.field},${sort.direction}`);
    const response = await apiClient.get<PageResponse<Opportunity>>('/opportunities', { params });
    return response.data;
  },

  // GET /api/opportunities/board (every stage; Won/Lost closed in the last 90 days)
  getBoard: async (filters: OpportunityFilters): Promise<PipelineBoard> => {
    const response = await apiClient.get<PipelineBoard>('/opportunities/board', { params: filterParams(filters) });
    return response.data;
  },

  // GET /api/opportunities/summary (same filters)
  getSummary: async (filters: OpportunityFilters): Promise<PipelineSummary> => {
    const response = await apiClient.get<PipelineSummary>('/opportunities/summary', { params: filterParams(filters) });
    return response.data;
  },

  getOpportunity: async (id: string): Promise<Opportunity> => {
    const response = await apiClient.get<Opportunity>(`/opportunities/${id}`);
    return response.data;
  },

  createOpportunity: async (payload: CreateOpportunityDTO): Promise<Opportunity> => {
    const response = await apiClient.post<Opportunity>('/opportunities', payload);
    return response.data;
  },

  updateOpportunity: async (id: string, payload: UpdateOpportunityDTO): Promise<Opportunity> => {
    const response = await apiClient.patch<Opportunity>(`/opportunities/${id}`, payload);
    return response.data;
  },

  // POST /api/opportunities/:id/stage (Won needs finalValue + closedDate, Lost needs lostReason)
  changeStage: async (id: string, payload: ChangeStageDTO): Promise<Opportunity> => {
    const response = await apiClient.post<Opportunity>(`/opportunities/${id}/stage`, payload);
    return response.data;
  },

  getHistory: async (id: string): Promise<StageHistoryEntry[]> => {
    const response = await apiClient.get<StageHistoryEntry[]>(`/opportunities/${id}/history`);
    return response.data;
  },

  getExchangeRate: async (): Promise<ExchangeRate> => {
    const response = await apiClient.get<ExchangeRate>('/settings/exchange-rate');
    return response.data;
  },

  // PUT /api/settings/exchange-rate (pipeline.settings)
  setExchangeRate: async (usdToThb: number): Promise<ExchangeRate> => {
    const response = await apiClient.put<ExchangeRate>('/settings/exchange-rate', { usdToThb });
    return response.data;
  },
};

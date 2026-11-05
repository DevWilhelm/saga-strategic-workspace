import type { SortState } from './common';
import type { DealSide } from './account';

// Pipeline deals (OPPORTUNITY, proposed in docs/pipeline-api-contract.md; not in
// the ERD yet, see DL-04). One deal = one service sold to one account through
// one interviewed contact. All values are in USD.

export const OPPORTUNITY_STAGES = ['QUALIFIED', 'PROPOSAL', 'NEGOTIATION', 'WON', 'LOST'] as const;
export type OpportunityStage = (typeof OPPORTUNITY_STAGES)[number];

export const OPEN_STAGES: OpportunityStage[] = ['QUALIFIED', 'PROPOSAL', 'NEGOTIATION'];
export const isOpenStage = (stage: OpportunityStage) => OPEN_STAGES.includes(stage);

export const STAGE_LABELS: Record<OpportunityStage, string> = {
  QUALIFIED: 'Qualified',
  PROPOSAL: 'Proposal',
  NEGOTIATION: 'Negotiation',
  WON: 'Won',
  LOST: 'Lost',
};

// Default chance of winning per stage, in percent.
export const STAGE_PROBABILITY: Record<OpportunityStage, number> = {
  QUALIFIED: 20,
  PROPOSAL: 50,
  NEGOTIATION: 75,
  WON: 100,
  LOST: 0,
};

export const LOST_REASONS = ['PRICE', 'TIMING', 'COMPETITOR', 'NO_BUDGET', 'NO_DECISION', 'OTHER'] as const;
export type LostReason = (typeof LOST_REASONS)[number];

export const LOST_REASON_LABELS: Record<LostReason, string> = {
  PRICE: 'Price or fees',
  TIMING: 'Timing',
  COMPETITOR: 'Chose a competitor',
  NO_BUDGET: 'No budget',
  NO_DECISION: 'No decision made',
  OTHER: 'Other',
};

// Open and in the same stage for longer than this many days.
export const STALE_AFTER_DAYS = 30;
// Won/Lost deals closed within this many days show on the board and in the summary.
export const CLOSED_WINDOW_DAYS = 90;

export const OPPORTUNITY_NAME_MAX = 200;
export const OPPORTUNITY_NOTE_MAX = 2000;

export interface Opportunity {
  id: string;
  name: string;
  accountId: string;
  accountName: string;
  contactId: string;
  contactName: string;
  businessLineId: string; // shown as Service: what is being sold
  businessLineName: string;
  serviceId: string | null; // shown as Industry: read from the account
  serviceName: string | null;
  ownerId: string;
  ownerName: string;
  ownerManagerId: string | null;
  dealSide: DealSide | null;
  stage: OpportunityStage;
  probability: number | null; // per-deal override; null = stage default
  effectiveProbability: number;
  estimatedValue: number;
  finalValue: number | null;
  value: number; // finalValue once won, otherwise estimatedValue
  weightedValue: number;
  expectedCloseDate: string; // YYYY-MM-DD
  proposalDate: string | null;
  closedDate: string | null;
  lostReason: LostReason | null;
  stageChangedDate: string;
  daysInStage: number;
  isStale: boolean;
  nextFollowUpDate: string | null;
  note: string | null;
  createdBy: string;
  createdByName: string;
  createdDate: string;
  updatedBy: string;
  updatedByName: string;
  updatedDate: string;
}

export interface OpportunityFilters {
  q?: string;
  ownerId?: string; // 'me' or a user id; omitted for everyone
  businessLineId?: string;
  serviceId?: string;
  accountId?: string;
  contactId?: string;
}

export interface OpportunityListParams extends OpportunityFilters {
  stage?: OpportunityStage;
  closedWithinDays?: number;
  page: number; // 0-based
  size: number;
  sort?: SortState;
}

export interface PipelineColumn {
  stage: OpportunityStage;
  count: number;
  value: number;
  weightedValue: number;
  items: Opportunity[];
}

export interface PipelineBoard {
  columns: PipelineColumn[];
}

export interface PipelineSummary {
  openCount: number;
  pipelineValue: number;
  weightedValue: number;
  wonCount: number;
  lostCount: number;
  winRate: number | null;
  wonValue: number;
  averageDeal: number | null;
  averageCycleDays: number | null;
  staleCount: number;
  closedWithinDays: number;
}

export interface CreateOpportunityDTO {
  contactId: string;
  businessLineId: string;
  name?: string | null;
  estimatedValue: number;
  expectedCloseDate: string;
  probability?: number | null;
  ownerId?: string | null;
  note?: string | null;
  allowDuplicate?: boolean;
}

export type UpdateOpportunityDTO = Partial<Omit<CreateOpportunityDTO, 'contactId' | 'allowDuplicate'>>;

export interface ChangeStageDTO {
  stage: OpportunityStage;
  finalValue?: number | null;
  closedDate?: string | null;
  lostReason?: LostReason | null;
  note?: string | null;
}

export interface StageHistoryEntry {
  id: string;
  fromStage: OpportunityStage | null;
  toStage: OpportunityStage;
  changedBy: string;
  changedByName: string;
  changedDate: string; // ISO timestamp
  note: string | null;
}

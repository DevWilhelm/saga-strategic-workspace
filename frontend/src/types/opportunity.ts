import type { SortState } from './common';
import type { DealSide } from './account';

// Pipeline deals (OPPORTUNITY, proposed in docs/pipeline-api-contract.md; not in
// the ERD yet, see DL-04). One deal = one service sold to one account through
// one interviewed contact. All values are in USD.
//
// Financial / M&A deals live in the separate FA Pipeline: same record, their own
// stages, and estimatedValue holds SAGASIA's commission (fee × share), so totals,
// win rate and stale deals work the same in both pipelines.

export const PIPELINES = ['GENERAL', 'FA'] as const;
export type PipelineKind = (typeof PIPELINES)[number];

export const OPPORTUNITY_STAGES = ['QUALIFIED', 'PROPOSAL', 'NEGOTIATION', 'WON', 'LOST'] as const;
export const FA_STAGES = ['OUTREACH', 'CALL_SETUP', 'MEETING', 'NEGOTIATION', 'WON', 'LOST'] as const;
export type OpportunityStage = (typeof OPPORTUNITY_STAGES)[number] | (typeof FA_STAGES)[number];

export const isOpenStage = (stage: OpportunityStage) => stage !== 'WON' && stage !== 'LOST';

export const stagesOf = (pipeline: PipelineKind): readonly OpportunityStage[] =>
  pipeline === 'FA' ? FA_STAGES : OPPORTUNITY_STAGES;

export const STAGE_LABELS: Record<OpportunityStage, string> = {
  OUTREACH: 'Outreach',
  CALL_SETUP: 'Call Setup',
  MEETING: 'Meeting',
  QUALIFIED: 'Qualified',
  PROPOSAL: 'Proposal',
  NEGOTIATION: 'Negotiation',
  WON: 'Won',
  LOST: 'Lost',
};

// Default chance of winning per stage, in percent.
const STAGE_PROBABILITY: Partial<Record<OpportunityStage, number>> = {
  QUALIFIED: 20,
  PROPOSAL: 50,
  NEGOTIATION: 75,
  WON: 100,
  LOST: 0,
};

// Starting values until the team replaces them from experience.
const FA_STAGE_PROBABILITY: Partial<Record<OpportunityStage, number>> = {
  OUTREACH: 5,
  CALL_SETUP: 10,
  MEETING: 25,
  NEGOTIATION: 60,
  WON: 100,
  LOST: 0,
};

export const stageProbability = (pipeline: PipelineKind, stage: OpportunityStage) =>
  (pipeline === 'FA' ? FA_STAGE_PROBABILITY : STAGE_PROBABILITY)[stage] ?? 0;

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
  pipeline: PipelineKind;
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
  // FA deals only. A deal is priced once it has both a fee and a share.
  projectValue: number | null; // for information; never counted as income
  projectFee: number | null;
  commissionPercent: number | null; // SAGASIA's share of the fee
  expectedCloseDate: string | null; // YYYY-MM-DD; required outside the FA Pipeline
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
  pipeline?: PipelineKind; // omitted: GENERAL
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
  unpricedCount: number; // open deals with no fee or share yet
  openProjectValue: number;
}

export interface CreateOpportunityDTO {
  contactId: string;
  pipeline?: PipelineKind; // omitted: GENERAL
  businessLineId?: string; // required outside the FA Pipeline
  name?: string | null;
  estimatedValue?: number; // required outside the FA Pipeline; FA computes it
  expectedCloseDate?: string | null;
  stage?: OpportunityStage | null; // FA only: the open stage to start in
  projectValue?: number | null;
  projectFee?: number | null;
  commissionPercent?: number | null;
  probability?: number | null;
  ownerId?: string | null;
  note?: string | null;
  allowDuplicate?: boolean;
}

export type UpdateOpportunityDTO = Partial<Omit<CreateOpportunityDTO, 'contactId' | 'pipeline' | 'stage' | 'allowDuplicate'>>;

export interface ChangeStageDTO {
  stage: OpportunityStage;
  finalValue?: number | null;
  projectFee?: number | null; // FA: final fee and share when Won
  commissionPercent?: number | null;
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

import {
  STALE_AFTER_DAYS,
  isOpenStage,
  stageProbability,
  type OpportunityStage,
  type PipelineKind,
  type PipelineSummary,
} from '../../../types/opportunity';

// Pipeline calculations, shared by the mock API and the screens. The backend
// computes the same numbers (docs/pipeline-api-contract.md). All values are USD.

interface Valued {
  pipeline?: PipelineKind; // omitted: GENERAL
  stage: OpportunityStage;
  probability: number | null;
  estimatedValue: number;
  finalValue: number | null;
}

interface Dated extends Valued {
  stageChangedDate: string;
  createdDate: string;
  closedDate: string | null;
  projectValue?: number | null;
  projectFee?: number | null;
  commissionPercent?: number | null;
}

const MS_PER_DAY = 24 * 60 * 60 * 1000;

const toDay = (iso: string) => {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return Date.UTC(y, m - 1, d);
};

export const daysBetween = (fromISO: string, toISO: string) =>
  Math.max(0, Math.round((toDay(toISO) - toDay(fromISO)) / MS_PER_DAY));

// Won is always 100% and Lost 0%; open stages use the override if set.
export const effectiveProbability = (deal: Pick<Valued, 'pipeline' | 'stage' | 'probability'>) =>
  isOpenStage(deal.stage) && deal.probability != null ? deal.probability : stageProbability(deal.pipeline ?? 'GENERAL', deal.stage);

// FA: SAGASIA's commission is its share of the project fee. Null until both are known.
export const faCommission = (fee: number | null | undefined, percent: number | null | undefined) =>
  fee == null || percent == null ? null : (fee * percent) / 100;

// Final value once won, otherwise the estimate.
export const dealValue = (deal: Valued) =>
  deal.stage === 'WON' && deal.finalValue != null ? deal.finalValue : deal.estimatedValue;

export const weightedValue = (deal: Valued) => (dealValue(deal) * effectiveProbability(deal)) / 100;

export const daysInStage = (deal: Pick<Dated, 'stageChangedDate'>, today: string) =>
  daysBetween(deal.stageChangedDate, today);

export const isStale = (deal: Pick<Dated, 'stage' | 'stageChangedDate'>, today: string) =>
  isOpenStage(deal.stage) && daysInStage(deal, today) > STALE_AFTER_DAYS;

// Won/Lost deals closed in the last `withinDays` days count toward win rate; null counts every
// closed deal, whenever it closed (the default since SPEC.md, section 13).
export const closedWithin = (deal: Pick<Dated, 'closedDate'>, today: string, withinDays: number | null) =>
  withinDays == null ||
  (!!deal.closedDate && daysBetween(deal.closedDate, today) <= withinDays && deal.closedDate <= today);

const round = (n: number, places = 0) => {
  const f = 10 ** places;
  return Math.round(n * f) / f;
};

export const summarize = (
  deals: Dated[],
  today: string,
  withinDays: number | null = null
): PipelineSummary => {
  const open = deals.filter((d) => isOpenStage(d.stage));
  const won = deals.filter((d) => d.stage === 'WON' && closedWithin(d, today, withinDays));
  const lost = deals.filter((d) => d.stage === 'LOST' && closedWithin(d, today, withinDays));
  const wonValue = won.reduce((sum, d) => sum + dealValue(d), 0);
  const decided = won.length + lost.length;

  return {
    openCount: open.length,
    pipelineValue: round(open.reduce((sum, d) => sum + dealValue(d), 0)),
    weightedValue: round(open.reduce((sum, d) => sum + weightedValue(d), 0)),
    wonCount: won.length,
    lostCount: lost.length,
    winRate: decided ? round((won.length / decided) * 100, 1) : null,
    wonValue: round(wonValue),
    averageDeal: won.length ? round(wonValue / won.length) : null,
    averageCycleDays: won.length
      ? round(won.reduce((sum, d) => sum + daysBetween(d.createdDate, d.closedDate as string), 0) / won.length)
      : null,
    staleCount: open.filter((d) => isStale(d, today)).length,
    closedWithinDays: withinDays,
    unpricedCount: open.filter((d) => d.pipeline === 'FA' && faCommission(d.projectFee, d.commissionPercent) == null).length,
    openProjectValue: round(open.reduce((sum, d) => sum + (d.projectValue ?? 0), 0)),
  };
};

// "$105,000"; compact "$105K" for tight spaces.
export const formatMoney = (amount: number, compact = false) =>
  new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 0,
    maximumFractionDigits: compact ? 1 : 0,
    notation: compact ? 'compact' : 'standard',
  }).format(amount);

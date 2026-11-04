import { describe, expect, it } from 'vitest';
import { effectiveProbability, isStale, summarize, valueThb, weightedValueThb } from '../utils/pipelineMath';
import type { Currency, OpportunityStage } from '../../../types/opportunity';

const TODAY = '2026-10-31';

const deal = (overrides: Partial<{
  stage: OpportunityStage;
  probability: number | null;
  currency: Currency;
  estimatedValue: number;
  finalValue: number | null;
  exchangeRate: number | null;
  stageChangedDate: string;
  createdDate: string;
  closedDate: string | null;
}> = {}) => ({
  stage: 'QUALIFIED' as OpportunityStage,
  probability: null,
  currency: 'THB' as Currency,
  estimatedValue: 1_000_000,
  finalValue: null,
  exchangeRate: null,
  stageChangedDate: '2026-10-20',
  createdDate: '2026-10-01',
  closedDate: null,
  ...overrides,
});

describe('pipeline math', () => {
  it('uses the stage default chance unless an open deal overrides it', () => {
    expect(effectiveProbability(deal({ stage: 'PROPOSAL' }))).toBe(50);
    expect(effectiveProbability(deal({ stage: 'PROPOSAL', probability: 65 }))).toBe(65);
    // Won and Lost ignore any override.
    expect(effectiveProbability(deal({ stage: 'WON', probability: 40 }))).toBe(100);
    expect(effectiveProbability(deal({ stage: 'LOST', probability: 40 }))).toBe(0);
  });

  it('converts USD with today’s rate, but a won USD deal keeps its locked rate', () => {
    expect(valueThb(deal({ currency: 'USD', estimatedValue: 20_000 }), 33)).toBe(660_000);
    expect(weightedValueThb(deal({ currency: 'USD', estimatedValue: 20_000, stage: 'PROPOSAL' }), 33)).toBe(330_000);
    const won = deal({ stage: 'WON', currency: 'USD', estimatedValue: 20_000, finalValue: 18_000, exchangeRate: 32 });
    expect(valueThb(won, 40)).toBe(576_000);
  });

  it('flags open deals with no stage change for more than 30 days', () => {
    expect(isStale(deal({ stageChangedDate: '2026-09-30' }), TODAY)).toBe(true);
    expect(isStale(deal({ stageChangedDate: '2026-10-01' }), TODAY)).toBe(false);
    expect(isStale(deal({ stage: 'WON', stageChangedDate: '2026-01-01' }), TODAY)).toBe(false);
  });

  it('adds up the design example: 2.3M pipeline, 1.05M forecast', () => {
    const summary = summarize(
      [
        deal({ stage: 'QUALIFIED', estimatedValue: 1_000_000 }),
        deal({ stage: 'PROPOSAL', estimatedValue: 500_000 }),
        deal({ stage: 'NEGOTIATION', estimatedValue: 800_000 }),
      ],
      33,
      TODAY
    );
    expect(summary.openCount).toBe(3);
    expect(summary.pipelineValueThb).toBe(2_300_000);
    expect(summary.weightedValueThb).toBe(1_050_000);
    expect(summary.winRate).toBeNull();
  });

  it('counts win rate, deal size and cycle only for deals closed in the window', () => {
    const summary = summarize(
      [
        deal({ stage: 'WON', finalValue: 3_000_000, createdDate: '2026-09-01', closedDate: '2026-10-11' }),
        deal({ stage: 'WON', currency: 'USD', estimatedValue: 50_000, finalValue: 50_000, exchangeRate: 32, createdDate: '2026-08-01', closedDate: '2026-09-30' }),
        deal({ stage: 'LOST', closedDate: '2026-10-20' }),
        deal({ stage: 'LOST', closedDate: '2026-03-01' }), // outside 90 days
        deal({ stage: 'PROPOSAL', currency: 'USD', estimatedValue: 10_000 }),
      ],
      33,
      TODAY
    );
    expect(summary.wonCount).toBe(2);
    expect(summary.lostCount).toBe(1);
    expect(summary.winRate).toBe(66.7);
    expect(summary.wonValueThb).toBe(4_600_000);
    expect(summary.averageDealThb).toBe(2_300_000);
    expect(summary.averageCycleDays).toBe(50);
    expect(summary.openValueByCurrency).toEqual({ THB: 0, USD: 10_000 });
  });
});

import { describe, expect, it } from 'vitest';
import { dealValue, effectiveProbability, isStale, summarize, weightedValue } from '../utils/pipelineMath';
import type { OpportunityStage } from '../../../types/opportunity';

const TODAY = '2026-10-31';

const deal = (overrides: Partial<{
  stage: OpportunityStage;
  probability: number | null;
  estimatedValue: number;
  finalValue: number | null;
  stageChangedDate: string;
  createdDate: string;
  closedDate: string | null;
}> = {}) => ({
  stage: 'QUALIFIED' as OpportunityStage,
  probability: null,
  estimatedValue: 100_000,
  finalValue: null,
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

  it('values a deal at its estimate, or its final value once won', () => {
    expect(dealValue(deal({ estimatedValue: 20_000 }))).toBe(20_000);
    expect(weightedValue(deal({ estimatedValue: 20_000, stage: 'PROPOSAL' }))).toBe(10_000);
    expect(dealValue(deal({ stage: 'WON', estimatedValue: 20_000, finalValue: 18_000 }))).toBe(18_000);
  });

  it('flags open deals with no stage change for more than 30 days', () => {
    expect(isStale(deal({ stageChangedDate: '2026-09-30' }), TODAY)).toBe(true);
    expect(isStale(deal({ stageChangedDate: '2026-10-01' }), TODAY)).toBe(false);
    expect(isStale(deal({ stage: 'WON', stageChangedDate: '2026-01-01' }), TODAY)).toBe(false);
  });

  it('adds up the design example: $230K pipeline, $105K forecast', () => {
    const summary = summarize(
      [
        deal({ stage: 'QUALIFIED', estimatedValue: 100_000 }),
        deal({ stage: 'PROPOSAL', estimatedValue: 50_000 }),
        deal({ stage: 'NEGOTIATION', estimatedValue: 80_000 }),
      ],
      TODAY
    );
    expect(summary.openCount).toBe(3);
    expect(summary.pipelineValue).toBe(230_000);
    expect(summary.weightedValue).toBe(105_000);
    expect(summary.winRate).toBeNull();
  });

  it('counts win rate, deal size and cycle only for deals closed in a window, when one is given', () => {
    const summary = summarize(
      [
        deal({ stage: 'WON', finalValue: 90_000, createdDate: '2026-09-01', closedDate: '2026-10-11' }),
        deal({ stage: 'WON', estimatedValue: 50_000, finalValue: 50_000, createdDate: '2026-08-01', closedDate: '2026-09-30' }),
        deal({ stage: 'LOST', closedDate: '2026-10-20' }),
        deal({ stage: 'LOST', closedDate: '2026-03-01' }), // outside 90 days
        deal({ stage: 'PROPOSAL', estimatedValue: 10_000 }),
      ],
      TODAY,
      90
    );
    expect(summary.closedWithinDays).toBe(90);
    expect(summary.wonCount).toBe(2);
    expect(summary.lostCount).toBe(1);
    expect(summary.winRate).toBe(66.7);
    expect(summary.wonValue).toBe(140_000);
    expect(summary.averageDeal).toBe(70_000);
    expect(summary.averageCycleDays).toBe(50);
    expect(summary.pipelineValue).toBe(10_000);
  });

  it('counts every closed deal by default, whenever it closed (SPEC.md, section 13)', () => {
    const summary = summarize(
      [
        deal({ stage: 'WON', finalValue: 90_000, createdDate: '2026-09-01', closedDate: '2026-10-11' }),
        deal({ stage: 'LOST', closedDate: '2026-10-20' }),
        deal({ stage: 'LOST', closedDate: '2025-03-01' }),
        deal({ stage: 'WON', finalValue: 30_000, createdDate: '2024-01-01', closedDate: '2024-02-10' }),
      ],
      TODAY
    );
    expect(summary.closedWithinDays).toBeNull();
    expect(summary).toMatchObject({ wonCount: 2, lostCount: 2, winRate: 50, wonValue: 120_000 });
  });
});

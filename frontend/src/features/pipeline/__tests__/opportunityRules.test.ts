import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { apiClient } from '../../../api/client';
import { getApiErrorInfo } from '../../../api/errors';
import { opportunitiesApi } from '../../../api/opportunitiesApi';
import { createMswAdapter } from '../../../test/mswAdapter';
import { opportunityHandlers, resetPipelineStore } from '../../../mocks/handlers/opportunities';
import { mockStore } from '../../../mocks/store';
import { todayISO } from '../../../utils/dates';

// The rules in docs/pipeline-api-contract.md, as the mock API enforces them.

const originalAdapter = apiClient.defaults.adapter;

const signInAs = (userId: 'usr-ploy' | 'usr-1') => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

// Resolves with the error details, or null if the call succeeded.
const failure = (call: Promise<unknown>) => call.then(() => null, (e) => getApiErrorInfo(e));

const newDeal = { businessLineId: 'bl-customized', estimatedValue: 50_000, expectedCloseDate: '2027-01-31' };

describe('pipeline deal rules', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(opportunityHandlers);
    resetPipelineStore();
    signInAs('usr-ploy'); // ADMIN, manager of Danai (usr-1)
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  it('only starts deals from interviewed contacts', async () => {
    signInAs('usr-1');
    const error = await failure(opportunitiesApi.createOpportunity({ ...newDeal, contactId: 'cnt-014' }));
    expect(error?.status).toBe(422);
    expect(error?.message).toMatch(/interviewed/i);
  });

  it('creates a Qualified deal owned by the contact’s owner and marks the account interviewed', async () => {
    signInAs('usr-1');
    const created = await opportunitiesApi.createOpportunity({ ...newDeal, contactId: 'cnt-003' });
    expect(created).toMatchObject({
      stage: 'QUALIFIED',
      ownerId: 'usr-1',
      accountId: 'acc-001',
      name: 'Siam Care – Customized Services',
      effectiveProbability: 20,
      weightedValue: 10_000,
    });
    expect(mockStore.accounts.find((a) => a.id === 'acc-001')?.stage).toBe('INTERVIEWED');
    const history = await opportunitiesApi.getHistory(created.id);
    expect(history).toHaveLength(1);
    expect(history[0]).toMatchObject({ fromStage: null, toStage: 'QUALIFIED', changedByName: 'Danai K.' });
  });

  it('records the Service being sold and reads the Industry from the account', async () => {
    signInAs('usr-1');
    const created = await opportunitiesApi.createOpportunity({ ...newDeal, contactId: 'cnt-003' });
    expect(created).toMatchObject({
      businessLineId: 'bl-customized',
      businessLineName: 'Customized Services',
      serviceId: 'srv-healthcare',
      serviceName: 'Healthcare & Life Sciences',
    });

    // Filters use the deal's Service and the account's Industry.
    const byService = await opportunitiesApi.getSummary({ businessLineId: 'bl-strategy' });
    expect(byService.openCount).toBe(2); // opp-001, opp-007
    const byIndustry = await opportunitiesApi.getSummary({ serviceId: 'srv-healthcare' });
    expect(byIndustry.openCount).toBeGreaterThan(0);
    // Financial / M&A deals are in the FA Pipeline.
    expect((await opportunitiesApi.getSummary({ businessLineId: 'bl-financial-ma' })).openCount).toBe(0);
  });

  it('warns about a second open deal for the same account and service', async () => {
    // opp-001 is open for Siam Care / Strategy & Growth.
    const input = { ...newDeal, contactId: 'cnt-001', businessLineId: 'bl-strategy' };
    const error = await failure(opportunitiesApi.createOpportunity(input));
    expect(error?.status).toBe(409);
    const created = await opportunitiesApi.createOpportunity({ ...input, allowDuplicate: true });
    expect(created.stage).toBe('QUALIFIED');
  });

  it('lets Members move only their own deals, and never reopen one', async () => {
    signInAs('usr-1');
    // opp-001 belongs to Ploy.
    expect((await failure(opportunitiesApi.changeStage('opp-001', { stage: 'NEGOTIATION' })))?.status).toBe(403);
    // opp-011 is Danai's own Lost deal.
    const reopen = await failure(opportunitiesApi.changeStage('opp-011', { stage: 'QUALIFIED' }));
    expect(reopen?.status).toBe(403);
    expect(reopen?.message).toMatch(/only admins/i);
  });

  it('needs a final value and signed date to win, and then values the deal at it', async () => {
    // opp-002: Danai's $380,000 deal, which Ploy manages as her manager.
    const missing = await failure(opportunitiesApi.changeStage('opp-002', { stage: 'WON' }));
    expect(missing?.fieldErrors.map((f) => f.field)).toEqual(['finalValue', 'closedDate']);

    const won = await opportunitiesApi.changeStage('opp-002', { stage: 'WON', finalValue: 400_000, closedDate: todayISO() });
    expect(won).toMatchObject({ stage: 'WON', value: 400_000, weightedValue: 400_000, effectiveProbability: 100 });
  });

  it('needs a reason to lose a deal', async () => {
    const error = await failure(opportunitiesApi.changeStage('opp-003', { stage: 'LOST' }));
    expect(error?.fieldErrors[0]?.field).toBe('lostReason');
    const lost = await opportunitiesApi.changeStage('opp-003', { stage: 'LOST', lostReason: 'NO_BUDGET' });
    expect(lost).toMatchObject({ stage: 'LOST', lostReason: 'NO_BUDGET', closedDate: todayISO() });
  });

  it('summarises open value in USD and win rate over all time', async () => {
    const summary = await opportunitiesApi.getSummary({});
    expect(summary.openCount).toBe(7);
    expect(summary).toMatchObject({ pipelineValue: 798_000, weightedValue: 485_550 });
    // Won: opp-008, opp-009. Lost: opp-010, and opp-011 150 days ago (any date counts, SPEC.md section 13).
    expect(summary).toMatchObject({ wonCount: 2, lostCount: 2, winRate: 50, wonValue: 170_000, closedWithinDays: null });
    expect(summary.staleCount).toBe(2); // opp-004 and opp-006
  });
});

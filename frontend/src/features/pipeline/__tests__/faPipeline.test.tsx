import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { PipelinePage } from '../pages/PipelinePage';
import { effectiveProbability, faCommission } from '../utils/pipelineMath';
import { handlers } from '../../../mocks/handlers';
import { resetPipelineStore } from '../../../mocks/handlers/opportunities';
import { mockStore } from '../../../mocks/store';
import { apiClient } from '../../../api/client';
import { getApiErrorInfo } from '../../../api/errors';
import { opportunitiesApi } from '../../../api/opportunitiesApi';
import { createMswAdapter } from '../../../test/mswAdapter';
import { todayISO } from '../../../utils/dates';
import type { PipelineKind } from '../../../types/opportunity';

const originalAdapter = apiClient.defaults.adapter;
const failure = (call: Promise<unknown>) => call.then(() => null, (e) => getApiErrorInfo(e));
const FA = { pipeline: 'FA' as const };

const renderPage = (pipeline: PipelineKind) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter>
          <PipelinePage pipeline={pipeline} />
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

const findCard = (name: string) => screen.findByRole('article', { name }, { timeout: 3000 });

describe('FA pipeline', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(handlers);
    resetPipelineStore();
    sessionStorage.setItem('crm.accessToken', 'mock-token.usr-ploy');
    sessionStorage.setItem('dev_mock_user_id', 'usr-ploy'); // ADMIN, manager of Danai
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  describe('calculations', () => {
    it('works out commission as fee × share, and only once both are known', () => {
      expect(faCommission(100_000, 20)).toBe(20_000);
      expect(faCommission(100_000, null)).toBeNull();
      expect(faCommission(null, 20)).toBeNull();
    });

    it('uses its own chance per stage, without changing the current Pipeline', () => {
      expect(effectiveProbability({ pipeline: 'FA', stage: 'OUTREACH', probability: null })).toBe(5);
      expect(effectiveProbability({ pipeline: 'FA', stage: 'NEGOTIATION', probability: null })).toBe(60);
      expect(effectiveProbability({ pipeline: 'FA', stage: 'NEGOTIATION', probability: 80 })).toBe(80);
      expect(effectiveProbability({ stage: 'NEGOTIATION', probability: null })).toBe(75);
    });

    it('totals commission, never project value, and counts unpriced deals as $0', async () => {
      const summary = await opportunitiesApi.getSummary(FA);
      expect(summary).toMatchObject({
        openCount: 7,
        pipelineValue: 80_000, // $20K + $20K + $40K
        weightedValue: 41_000, // $5K at 25% + $12K at 60% + $24K at 60%
        unpricedCount: 4,
        openProjectValue: 41_000_000,
        wonCount: 2,
        lostCount: 1,
        winRate: 66.7,
        wonValue: 174_000, // $150K + $24K
        staleCount: 1,
      });
    });

    it('recalculates when the fee or share changes', async () => {
      const updated = await opportunitiesApi.updateOpportunity('fa-004', { commissionPercent: 25 }); // fee $160K, Meeting
      expect(updated).toMatchObject({ value: 40_000, weightedValue: 10_000 });
    });
  });

  describe('keeping the two pipelines apart', () => {
    it('leaves the current Pipeline’s deals and totals as they were', async () => {
      const general = await opportunitiesApi.getSummary({});
      expect(general).toMatchObject({ openCount: 7, pipelineValue: 798_000, weightedValue: 485_550, unpricedCount: 0 });
      const board = await opportunitiesApi.getBoard({});
      expect(board.columns.map((c) => c.stage)).toEqual(['QUALIFIED', 'PROPOSAL', 'NEGOTIATION', 'WON', 'LOST']);
      expect(board.columns.flatMap((c) => c.items).every((d) => d.pipeline === 'GENERAL')).toBe(true);
    });

    it('gives the FA board its own stages and only FA deals', async () => {
      const board = await opportunitiesApi.getBoard(FA);
      expect(board.columns.map((c) => c.stage)).toEqual(['OUTREACH', 'CALL_SETUP', 'MEETING', 'NEGOTIATION', 'WON', 'LOST']);
      const deals = board.columns.flatMap((c) => c.items);
      expect(deals.every((d) => d.pipeline === 'FA' && d.businessLineName === 'Financial / M&A')).toBe(true);
    });

    it('won’t add a Financial / M&A deal to the current Pipeline', async () => {
      const error = await failure(
        opportunitiesApi.createOpportunity({
          contactId: 'cnt-003',
          businessLineId: 'bl-financial-ma',
          estimatedValue: 1000,
          expectedCloseDate: '2027-01-31',
        })
      );
      expect(error?.fieldErrors[0]?.field).toBe('businessLineId');
    });

    it('won’t move a deal to a stage from the other pipeline', async () => {
      expect((await failure(opportunitiesApi.changeStage('fa-006', { stage: 'PROPOSAL' })))?.fieldErrors[0]?.field).toBe('stage');
      expect((await failure(opportunitiesApi.changeStage('opp-001', { stage: 'MEETING' })))?.fieldErrors[0]?.field).toBe('stage');
    });
  });

  describe('deal rules', () => {
    it('starts from just a contact who isn’t interviewed yet, without touching the account', async () => {
      const contact = mockStore.contacts.find((c) => c.id === 'cnt-025');
      contact!.stage = 'PRELIMINARY';
      const accountStage = mockStore.accounts.find((a) => a.id === contact!.companyId)?.stage;

      const created = await opportunitiesApi.createOpportunity({ ...FA, contactId: 'cnt-025', allowDuplicate: true });

      expect(created).toMatchObject({
        pipeline: 'FA',
        stage: 'OUTREACH',
        businessLineName: 'Financial / M&A',
        value: 0,
        weightedValue: 0,
        projectFee: null,
        expectedCloseDate: null,
      });
      expect(mockStore.accounts.find((a) => a.id === contact!.companyId)?.stage).toBe(accountStage);
      expect((await opportunitiesApi.getHistory(created.id))[0]).toMatchObject({ fromStage: null, toStage: 'OUTREACH' });
    });

    it('can start at a later stage, but not at Won', async () => {
      const meeting = await opportunitiesApi.createOpportunity({ ...FA, contactId: 'cnt-025', stage: 'MEETING', allowDuplicate: true });
      expect(meeting.stage).toBe('MEETING');
      const won = await opportunitiesApi.createOpportunity({ ...FA, contactId: 'cnt-025', stage: 'WON', allowDuplicate: true });
      expect(won.stage).toBe('OUTREACH');
    });

    it('warns about a second open FA deal for the same account', async () => {
      // fa-001 is open for cnt-014's account; cnt-017 is at the same account.
      const error = await failure(opportunitiesApi.createOpportunity({ ...FA, contactId: 'cnt-017' }));
      expect(error?.status).toBe(409);
      expect((await opportunitiesApi.createOpportunity({ ...FA, contactId: 'cnt-017', allowDuplicate: true })).stage).toBe('OUTREACH');
    });

    it('checks fee and share', async () => {
      const error = await failure(
        opportunitiesApi.createOpportunity({ ...FA, contactId: 'cnt-025', projectFee: -5, commissionPercent: 120, allowDuplicate: true })
      );
      expect(error?.fieldErrors.map((f) => f.field)).toEqual(['projectFee', 'commissionPercent']);
    });

    it('needs the final fee, share and signed date to win, then locks them', async () => {
      const missing = await failure(opportunitiesApi.changeStage('fa-001', { stage: 'WON' }));
      expect(missing?.fieldErrors.map((f) => f.field)).toEqual(['projectFee', 'commissionPercent', 'closedDate']);

      const won = await opportunitiesApi.changeStage('fa-006', {
        stage: 'WON',
        projectFee: 120_000,
        commissionPercent: 15,
        closedDate: todayISO(),
      });
      expect(won).toMatchObject({ stage: 'WON', value: 18_000, weightedValue: 18_000, finalValue: 18_000, effectiveProbability: 100 });

      const locked = await failure(opportunitiesApi.updateOpportunity('fa-006', { projectFee: 1 }));
      expect(locked?.status).toBe(422);
    });

    it('keeps the fee and share when an Admin reopens a won deal', async () => {
      const reopened = await opportunitiesApi.changeStage('fa-008', { stage: 'NEGOTIATION' });
      expect(reopened).toMatchObject({ projectFee: 300_000, commissionPercent: 50, finalValue: null, closedDate: null, value: 150_000 });
    });
  });

  describe('page', () => {
    it('shows FA stages, commission and unpriced deals', async () => {
      renderPage('FA');
      expect(screen.getByRole('heading', { name: 'FA Pipeline' })).toBeInTheDocument();

      const priced = await findCard('Hangang Biopharma – Series B Placement');
      expect(within(priced).getByText('$20,000')).toBeInTheDocument();
      expect(within(priced).getByText('Fee $100K × 20%')).toBeInTheDocument();
      expect(within(priced).getByText('Project $5M')).toBeInTheDocument();

      const noShare = await findCard('Saigon Pearl – Growth Funding');
      expect(within(noShare).getByText('Not priced yet')).toBeInTheDocument();
      expect(within(noShare).getByText('Fee $160K · share not set')).toBeInTheDocument();

      expect(await screen.findByRole('region', { name: /^Call Setup: 1 deal$/ }, { timeout: 3000 })).toBeInTheDocument();
      expect(await screen.findByText('Open commission', {}, { timeout: 3000 })).toBeInTheDocument();
      expect(screen.getByText('$80K')).toBeInTheDocument();
      expect(screen.getByText('7 open deals · 4 not priced yet')).toBeInTheDocument();
      expect(screen.queryByLabelText('Service')).not.toBeInTheDocument();
    });

    it('adds a deal from just a contact, showing the commission as you type', async () => {
      const user = userEvent.setup();
      renderPage('FA');
      await findCard('Hangang Biopharma – Series B Placement');

      await user.click(await screen.findByRole('button', { name: 'Add deal' }));
      const dialog = await screen.findByRole('dialog', { name: 'Add FA deal' });
      expect(within(dialog).queryByLabelText(/^Service/)).not.toBeInTheDocument();

      await user.type(within(dialog).getByLabelText(/Project fee/), '100000');
      await user.type(within(dialog).getByLabelText(/SAGASIA share/), '20');
      expect(within(dialog).getByText('Commission: $20,000.')).toBeInTheDocument();
      await user.clear(within(dialog).getByLabelText(/Project fee/));
      await user.clear(within(dialog).getByLabelText(/SAGASIA share/));

      const contact = within(dialog).getByLabelText(/^Contact/);
      await within(contact).findByRole('option', { name: /Ka-Ming Lau/ }, { timeout: 3000 });
      await user.selectOptions(contact, within(contact).getByRole('option', { name: /Ka-Ming Lau/ }));
      await user.type(within(dialog).getByLabelText(/Deal name/), 'Victoria Harbour – New Mandate');
      await user.click(within(dialog).getByRole('button', { name: 'Add FA deal' }));

      expect(await screen.findByText('Victoria Harbour – New Mandate added to Outreach.')).toBeInTheDocument();
    });

    it('asks for the final fee and share to win, showing the commission', async () => {
      const user = userEvent.setup();
      renderPage('FA');
      const card = await findCard('Hangang Biopharma – Series B Placement');

      await user.selectOptions(within(card).getByLabelText(/Move .* to stage/), 'WON');
      const dialog = await screen.findByRole('dialog', { name: 'Mark deal as won' });
      expect(within(dialog).getByLabelText(/Final project fee/)).toHaveValue(100000);
      expect(within(dialog).getByLabelText(/SAGASIA share/)).toHaveValue(20);
      expect(within(dialog).getByText('Commission: $20,000.')).toBeInTheDocument();

      await user.click(within(dialog).getByRole('button', { name: 'Mark won' }));
      expect(await screen.findByText('Hangang Biopharma – Series B Placement won: $20,000 commission.')).toBeInTheDocument();
    });

    it('offers to mark the contact as interviewed when a deal reaches Meeting', async () => {
      const user = userEvent.setup();
      const contact = mockStore.contacts.find((c) => c.id === 'cnt-014');
      contact!.stage = 'PRELIMINARY';
      renderPage('FA');
      const card = await findCard('Lanna Precision – Regional Expansion');
      await within(screen.getByLabelText('Whose deals')).findByRole('option', { name: 'Everyone' });

      await user.selectOptions(within(card).getByLabelText(/Move .* to stage/), 'MEETING');

      expect(await screen.findByText('Lanna Precision – Regional Expansion moved to Meeting.')).toBeInTheDocument();
      expect(await screen.findByRole('dialog', {}, { timeout: 3000 })).toHaveTextContent(contact!.name);
    });

    it('doesn’t ask again when the contact is already interviewed', async () => {
      const user = userEvent.setup();
      const contact = mockStore.contacts.find((c) => c.id === 'cnt-016');
      contact!.stage = 'INTERVIEWED';
      renderPage('FA');
      const card = await findCard('Irrawaddy Logistics – Asset Sale');

      await user.selectOptions(within(card).getByLabelText(/Move .* to stage/), 'MEETING');

      expect(await screen.findByText('Irrawaddy Logistics – Asset Sale moved to Meeting.')).toBeInTheDocument();
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it('takes Financial / M&A out of the current Pipeline’s filter and form', async () => {
      const user = userEvent.setup();
      renderPage('GENERAL');
      const filter = screen.getByLabelText('Service');
      await within(filter).findByRole('option', { name: 'Strategy & Growth' }, { timeout: 3000 });
      expect(within(filter).queryByRole('option', { name: 'Financial / M&A' })).not.toBeInTheDocument();

      // Add deal appears once the user's role has loaded.
      await user.click(await screen.findByRole('button', { name: 'Add deal' }));
      const dialog = await screen.findByRole('dialog', { name: 'Add deal to pipeline' });
      const service = within(dialog).getByLabelText(/^Service/);
      await within(service).findByRole('option', { name: 'Strategy & Growth' }, { timeout: 3000 });
      expect(within(service).queryByRole('option', { name: 'Financial / M&A' })).not.toBeInTheDocument();
    });
  });
});

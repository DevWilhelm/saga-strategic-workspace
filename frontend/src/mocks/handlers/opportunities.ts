import { http, HttpResponse, delay } from 'msw';
import { mockStore } from '../store';
import { businessRuleError, conflictError, notFoundError, paginate, parseSort, validationError } from './lookupHelpers';
import { can } from '../../lib/permissions';
import { addDaysISO, isISODate, todayISO } from '../../utils/dates';
import {
  closedWithin,
  daysInStage,
  effectiveProbability,
  isStale,
  summarize,
  valueThb,
  weightedValueThb,
} from '../../features/pipeline/utils/pipelineMath';
import {
  CLOSED_WINDOW_DAYS,
  CURRENCIES,
  EXCHANGE_RATE_MAX,
  EXCHANGE_RATE_MIN,
  LOST_REASONS,
  OPPORTUNITY_NAME_MAX,
  OPPORTUNITY_NOTE_MAX,
  OPPORTUNITY_STAGES,
  isOpenStage,
  type ChangeStageDTO,
  type CreateOpportunityDTO,
  type Currency,
  type ExchangeRate,
  type LostReason,
  type Opportunity,
  type OpportunityStage,
  type PipelineBoard,
  type StageHistoryEntry,
  type UpdateOpportunityDTO,
} from '../../types/opportunity';
import type { FieldValidationError } from '../../types/account';

// Pipeline deals (docs/pipeline-api-contract.md). Stored here, not in
// mockStore, until the OPPORTUNITY table is agreed (DL-04). Accounts,
// contacts, owners and services are read from mockStore so names stay in step.

interface StoredOpportunity {
  id: string;
  name: string;
  accountId: string;
  contactId: string;
  serviceId: string;
  ownerId: string;
  stage: OpportunityStage;
  probability: number | null;
  currency: Currency;
  estimatedValue: number;
  finalValue: number | null;
  exchangeRate: number | null;
  expectedCloseDate: string;
  proposalDate: string | null;
  closedDate: string | null;
  lostReason: LostReason | null;
  stageChangedDate: string;
  note: string | null;
  createdBy: string;
  createdDate: string;
  updatedBy: string;
  updatedDate: string;
}

// Seed deals, dated relative to today. Days are offsets from today.
interface SeedDeal {
  id: string;
  contactId: string;
  serviceId: string;
  stage: OpportunityStage;
  currency: Currency;
  estimatedValue: number;
  closeIn: number;
  createdAgo: number;
  stageAgo: number;
  probability?: number;
  finalValue?: number;
  exchangeRate?: number;
  lostReason?: LostReason;
  note?: string;
}

const SEED_DEALS: SeedDeal[] = [
  { id: 'opp-001', contactId: 'cnt-001', serviceId: 'srv-partnerships', stage: 'PROPOSAL', currency: 'THB', estimatedValue: 3500000, closeIn: 45, createdAgo: 30, stageAgo: 11, note: 'Board review in mid-December.' },
  { id: 'opp-002', contactId: 'cnt-004', serviceId: 'srv-ma', stage: 'NEGOTIATION', currency: 'USD', estimatedValue: 380000, closeIn: 20, createdAgo: 60, stageAgo: 8, note: 'Negotiating the success-fee cap.' },
  { id: 'opp-003', contactId: 'cnt-006', serviceId: 'srv-cdd', stage: 'QUALIFIED', currency: 'THB', estimatedValue: 1200000, closeIn: 75, createdAgo: 9, stageAgo: 9 },
  { id: 'opp-004', contactId: 'cnt-007', serviceId: 'srv-market-entry', stage: 'QUALIFIED', currency: 'USD', estimatedValue: 45000, closeIn: 60, createdAgo: 40, stageAgo: 40 },
  { id: 'opp-005', contactId: 'cnt-009', serviceId: 'srv-cdd', stage: 'QUALIFIED', currency: 'THB', estimatedValue: 900000, closeIn: 90, createdAgo: 3, stageAgo: 3, probability: 30, note: 'Warm intro from the CFO; higher chance than usual.' },
  { id: 'opp-006', contactId: 'cnt-010', serviceId: 'srv-ma', stage: 'PROPOSAL', currency: 'USD', estimatedValue: 120000, closeIn: 30, createdAgo: 50, stageAgo: 36 },
  { id: 'opp-007', contactId: 'cnt-011', serviceId: 'srv-partnerships', stage: 'NEGOTIATION', currency: 'THB', estimatedValue: 2800000, closeIn: 10, createdAgo: 70, stageAgo: 5 },
  { id: 'opp-008', contactId: 'cnt-002', serviceId: 'srv-ma', stage: 'WON', currency: 'THB', estimatedValue: 4000000, finalValue: 3800000, closeIn: -12, createdAgo: 80, stageAgo: 12, note: 'Engagement letter signed.' },
  { id: 'opp-009', contactId: 'cnt-008', serviceId: 'srv-market-entry', stage: 'WON', currency: 'USD', estimatedValue: 60000, finalValue: 55000, exchangeRate: 32.8, closeIn: -40, createdAgo: 95, stageAgo: 40 },
  { id: 'opp-010', contactId: 'cnt-013', serviceId: 'srv-cdd', stage: 'LOST', currency: 'THB', estimatedValue: 1500000, lostReason: 'COMPETITOR', closeIn: -20, createdAgo: 60, stageAgo: 20 },
  { id: 'opp-011', contactId: 'cnt-005', serviceId: 'srv-partnerships', stage: 'LOST', currency: 'USD', estimatedValue: 30000, lostReason: 'TIMING', closeIn: -150, createdAgo: 200, stageAgo: 150 },
];

const INITIAL_RATE = 33;

const buildSeed = (): StoredOpportunity[] => {
  const today = todayISO();
  return SEED_DEALS.map((s) => {
    const contact = mockStore.contacts.find((c) => c.id === s.contactId);
    const accountId = contact?.companyId ?? 'acc-001';
    const ownerId = contact?.ownerId ?? 'usr-ploy';
    const closed = !isOpenStage(s.stage);
    return {
      id: s.id,
      name: `${mockStore.accounts.find((a) => a.id === accountId)?.name ?? 'Account'} – ${
        mockStore.services.find((v) => v.id === s.serviceId)?.name ?? 'Service'
      }`,
      accountId,
      contactId: s.contactId,
      serviceId: s.serviceId,
      ownerId,
      stage: s.stage,
      probability: s.probability ?? null,
      currency: s.currency,
      estimatedValue: s.estimatedValue,
      finalValue: s.finalValue ?? null,
      exchangeRate: s.exchangeRate ?? (s.stage === 'WON' && s.currency === 'USD' ? INITIAL_RATE : null),
      expectedCloseDate: addDaysISO(today, s.closeIn),
      proposalDate: ['PROPOSAL', 'NEGOTIATION', 'WON'].includes(s.stage) ? addDaysISO(today, -Math.max(s.stageAgo, 1) - 2) : null,
      closedDate: closed ? addDaysISO(today, -s.stageAgo) : null,
      lostReason: s.lostReason ?? null,
      stageChangedDate: addDaysISO(today, -s.stageAgo),
      note: s.note ?? null,
      createdBy: ownerId,
      createdDate: addDaysISO(today, -s.createdAgo),
      updatedBy: ownerId,
      updatedDate: addDaysISO(today, -s.stageAgo),
    };
  });
};

// History rows remember their deal; the API returns them without it.
type StoredHistory = StageHistoryEntry & { opportunityId: string };

const buildHistory = (deals: StoredOpportunity[]): StoredHistory[] =>
  deals.flatMap((d) => {
    const created: StoredHistory = {
      id: `hist-${d.id}-1`,
      opportunityId: d.id,
      fromStage: null,
      toStage: 'QUALIFIED',
      changedBy: d.createdBy,
      changedByName: userName(d.createdBy),
      changedDate: `${d.createdDate}T09:00:00`,
      note: null,
    };
    if (d.stage === 'QUALIFIED') return [created];
    return [
      created,
      {
        id: `hist-${d.id}-2`,
        opportunityId: d.id,
        fromStage: 'QUALIFIED',
        toStage: d.stage,
        changedBy: d.updatedBy,
        changedByName: userName(d.updatedBy),
        changedDate: `${d.stageChangedDate}T10:30:00`,
        note: null,
      },
    ];
  });

const userName = (id: string) => mockStore.users.find((u) => u.id === id)?.name ?? 'Unknown user';

export const pipelineStore = {
  deals: [] as StoredOpportunity[],
  history: [] as StoredHistory[],
  rate: { usdToThb: INITIAL_RATE, updatedByName: 'Alex Mercer', updatedDate: '2026-10-01' } as ExchangeRate,
};

// Tests call this so each test starts from the seed deals and rate.
export const resetPipelineStore = () => {
  pipelineStore.deals = buildSeed();
  pipelineStore.history = buildHistory(pipelineStore.deals);
  pipelineStore.rate = { usdToThb: INITIAL_RATE, updatedByName: 'Alex Mercer', updatedDate: '2026-10-01' };
};
resetPipelineStore();

const managerOf = (userId: string) => mockStore.users.find((u) => u.id === userId)?.managerId ?? null;

const nextFollowUpOf = (contactId: string) =>
  mockStore.followUps
    .filter((f) => f.contactId === contactId && !f.isDone)
    .map((f) => f.dueDate)
    .sort()[0] ?? null;

const toOpportunity = (d: StoredOpportunity, today: string): Opportunity => {
  const rate = pipelineStore.rate.usdToThb;
  const account = mockStore.accounts.find((a) => a.id === d.accountId);
  return {
    ...d,
    accountName: account?.name ?? 'Unknown account',
    contactName: mockStore.contacts.find((c) => c.id === d.contactId)?.name ?? 'Unknown contact',
    serviceName: mockStore.services.find((s) => s.id === d.serviceId)?.name ?? 'Unknown service',
    ownerName: userName(d.ownerId),
    ownerManagerId: managerOf(d.ownerId),
    businessLineId: account?.businessLine?.id ?? account?.businessLineId ?? null,
    businessLineName: account?.businessLine?.name ?? null,
    dealSide: account?.dealSide ?? null,
    effectiveProbability: effectiveProbability(d),
    valueThb: valueThb(d, rate),
    weightedValueThb: weightedValueThb(d, rate),
    daysInStage: daysInStage(d, today),
    isStale: isStale(d, today),
    nextFollowUpDate: nextFollowUpOf(d.contactId),
    createdByName: userName(d.createdBy),
    updatedByName: userName(d.updatedBy),
  };
};

const currentUser = () => mockStore.getCurrentMockUser();
const mayManage = (ownerId: string) =>
  can('opportunity.manage', { ownerId, ownerManagerId: managerOf(ownerId) }, currentUser());
const isAdmin = () => ['SUPER_ADMIN', 'ADMIN'].includes(currentUser().role);

const forbidden = (message: string) =>
  HttpResponse.json({ status: 403, error: 'Forbidden', message }, { status: 403 });

// Shared filters: q, ownerId (me|id), businessLineId, serviceId, accountId, contactId.
const filtered = (url: URL, today: string) => {
  const p = url.searchParams;
  const q = p.get('q')?.toLowerCase().trim() || '';
  const ownerParam = p.get('ownerId');
  const ownerId = ownerParam === 'me' ? currentUser().id : ownerParam;
  return pipelineStore.deals
    .map((d) => toOpportunity(d, today))
    .filter((o) => !ownerId || o.ownerId === ownerId)
    .filter((o) => !p.get('businessLineId') || o.businessLineId === p.get('businessLineId'))
    .filter((o) => !p.get('serviceId') || o.serviceId === p.get('serviceId'))
    .filter((o) => !p.get('accountId') || o.accountId === p.get('accountId'))
    .filter((o) => !p.get('contactId') || o.contactId === p.get('contactId'))
    .filter(
      (o) =>
        !q ||
        o.name.toLowerCase().includes(q) ||
        o.accountName.toLowerCase().includes(q) ||
        o.contactName.toLowerCase().includes(q)
    );
};

const closedWindow = (url: URL) => {
  const n = parseInt(url.searchParams.get('closedWithinDays') || '', 10);
  return Number.isFinite(n) && n > 0 ? n : CLOSED_WINDOW_DAYS;
};

const validateFields = (
  body: Partial<CreateOpportunityDTO>,
  partial: boolean
): FieldValidationError[] => {
  const errors: FieldValidationError[] = [];
  const has = (k: keyof CreateOpportunityDTO) => !partial || body[k] !== undefined;
  if (!partial && !body.contactId) errors.push({ field: 'contactId', message: 'Choose an interviewed contact.' });
  if (has('serviceId') && !mockStore.services.some((s) => s.id === body.serviceId))
    errors.push({ field: 'serviceId', message: 'Choose a service.' });
  if (has('currency') && !CURRENCIES.includes(body.currency as Currency))
    errors.push({ field: 'currency', message: 'Choose THB or USD.' });
  if (has('estimatedValue') && !(typeof body.estimatedValue === 'number' && body.estimatedValue > 0))
    errors.push({ field: 'estimatedValue', message: 'Enter an estimated value above zero.' });
  if (has('expectedCloseDate') && !isISODate(body.expectedCloseDate))
    errors.push({ field: 'expectedCloseDate', message: 'Choose an expected close date.' });
  if (
    body.probability != null &&
    !(Number.isInteger(body.probability) && body.probability >= 0 && body.probability <= 100)
  )
    errors.push({ field: 'probability', message: 'Enter a whole number from 0 to 100, or leave it empty.' });
  if (body.name && body.name.trim().length > OPPORTUNITY_NAME_MAX)
    errors.push({ field: 'name', message: `Keep the name to ${OPPORTUNITY_NAME_MAX} characters or fewer.` });
  if (body.note && body.note.trim().length > OPPORTUNITY_NOTE_MAX)
    errors.push({ field: 'note', message: `Keep the note to ${OPPORTUNITY_NOTE_MAX} characters or fewer.` });
  if (body.ownerId && !mockStore.users.some((u) => u.id === body.ownerId && u.status === 'ACTIVE'))
    errors.push({ field: 'ownerId', message: 'Choose an active owner.' });
  return errors;
};

const addHistory = (deal: StoredOpportunity, fromStage: OpportunityStage | null, note: string | null) => {
  const user = currentUser();
  pipelineStore.history.unshift({
    id: `hist-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    opportunityId: deal.id,
    fromStage,
    toStage: deal.stage,
    changedBy: user.id,
    changedByName: user.name,
    changedDate: new Date().toISOString().slice(0, 19),
    note,
  });
};

export const opportunityHandlers = [
  // GET /api/settings/exchange-rate
  http.get('*/api/settings/exchange-rate', async () => {
    await delay(80);
    return HttpResponse.json(pipelineStore.rate);
  }),

  // PUT /api/settings/exchange-rate (pipeline.settings)
  http.put('*/api/settings/exchange-rate', async ({ request }) => {
    await delay(150);
    if (!currentUser().permissions.includes('pipeline.settings'))
      return forbidden('You do not have permission to change the exchange rate.');
    const body = (await request.json()) as { usdToThb?: number };
    const rate = Number(body.usdToThb);
    if (!Number.isFinite(rate) || rate < EXCHANGE_RATE_MIN || rate > EXCHANGE_RATE_MAX)
      return validationError([
        { field: 'usdToThb', message: `Enter a rate from ${EXCHANGE_RATE_MIN} to ${EXCHANGE_RATE_MAX}.` },
      ]);
    pipelineStore.rate = {
      usdToThb: Math.round(rate * 10000) / 10000,
      updatedByName: currentUser().name,
      updatedDate: todayISO(),
    };
    return HttpResponse.json(pipelineStore.rate);
  }),

  // GET /api/opportunities/board
  http.get('*/api/opportunities/board', async ({ request }) => {
    await delay(200);
    const today = todayISO();
    const url = new URL(request.url);
    const within = closedWindow(url);
    const deals = filtered(url, today).filter((o) => isOpenStage(o.stage) || closedWithin(o, today, within));
    const board: PipelineBoard = {
      columns: OPPORTUNITY_STAGES.map((stage) => {
        const items = deals
          .filter((o) => o.stage === stage)
          .sort((a, b) =>
            isOpenStage(stage)
              ? a.expectedCloseDate.localeCompare(b.expectedCloseDate)
              : (b.closedDate ?? '').localeCompare(a.closedDate ?? '')
          );
        return {
          stage,
          count: items.length,
          valueThb: Math.round(items.reduce((sum, o) => sum + o.valueThb, 0)),
          weightedValueThb: Math.round(items.reduce((sum, o) => sum + o.weightedValueThb, 0)),
          items: items.slice(0, 50),
        };
      }),
    };
    return HttpResponse.json(board);
  }),

  // GET /api/opportunities/summary
  http.get('*/api/opportunities/summary', async ({ request }) => {
    await delay(150);
    const today = todayISO();
    const url = new URL(request.url);
    return HttpResponse.json(summarize(filtered(url, today), pipelineStore.rate.usdToThb, today, closedWindow(url)));
  }),

  // GET /api/opportunities (paged)
  http.get('*/api/opportunities', async ({ request }) => {
    await delay(200);
    const today = todayISO();
    const url = new URL(request.url);
    const stage = url.searchParams.get('stage');
    const within = url.searchParams.get('closedWithinDays') ? closedWindow(url) : null;
    const sort = parseSort(
      url,
      ['expectedCloseDate', 'estimatedValue', 'name', 'stageChangedDate', 'updatedDate', 'valueThb'],
      'expectedCloseDate'
    );
    const items = filtered(url, today)
      .filter((o) => !stage || o.stage === stage)
      .filter((o) => within == null || isOpenStage(o.stage) || closedWithin(o, today, within))
      .sort((a, b) => {
        const key = sort.field as keyof Opportunity;
        const av = a[key] as string | number;
        const bv = b[key] as string | number;
        const result = typeof av === 'number' ? av - (bv as number) : String(av).localeCompare(String(bv));
        return sort.desc ? -result : result;
      });
    return HttpResponse.json(paginate(items, url));
  }),

  // GET /api/opportunities/:id/history
  http.get('*/api/opportunities/:id/history', async ({ params }) => {
    await delay(100);
    if (!pipelineStore.deals.some((d) => d.id === params.id)) return notFoundError('Deal not found.');
    const entries: StageHistoryEntry[] = pipelineStore.history
      .filter((h) => h.opportunityId === params.id)
      .sort((a, b) => b.changedDate.localeCompare(a.changedDate))
      .map((h) => ({
        id: h.id,
        fromStage: h.fromStage,
        toStage: h.toStage,
        changedBy: h.changedBy,
        changedByName: h.changedByName,
        changedDate: h.changedDate,
        note: h.note,
      }));
    return HttpResponse.json(entries);
  }),

  // GET /api/opportunities/:id
  http.get('*/api/opportunities/:id', async ({ params }) => {
    await delay(100);
    const deal = pipelineStore.deals.find((d) => d.id === params.id);
    if (!deal) return notFoundError('Deal not found.');
    return HttpResponse.json(toOpportunity(deal, todayISO()));
  }),

  // POST /api/opportunities
  http.post('*/api/opportunities', async ({ request }) => {
    await delay(250);
    const body = (await request.json()) as CreateOpportunityDTO;
    const errors = validateFields(body, false);
    if (errors.length) return validationError(errors);

    const contact = mockStore.contacts.find((c) => c.id === body.contactId);
    if (!contact) return validationError([{ field: 'contactId', message: 'Choose an interviewed contact.' }]);
    if (contact.stage !== 'INTERVIEWED')
      return businessRuleError('Only interviewed contacts can move to the pipeline. Mark the contact as interviewed first.');
    if (contact.isClosed || contact.status !== 'ACTIVE')
      return businessRuleError('This contact is closed or inactive. Reopen it before adding a deal.');
    const account = mockStore.accounts.find((a) => a.id === contact.companyId);
    if (!account || account.status !== 'ACTIVE')
      return businessRuleError("This contact's account is inactive. Activate the account before adding a deal.");
    if (!mayManage(contact.ownerId))
      return forbidden("You can only add deals for contacts you manage.");
    const ownerId = body.ownerId || contact.ownerId;
    if (ownerId !== contact.ownerId && !isAdmin())
      return forbidden('Only Admins can give a deal to someone else.');

    if (
      !body.allowDuplicate &&
      pipelineStore.deals.some((d) => d.accountId === account.id && d.serviceId === body.serviceId && isOpenStage(d.stage))
    )
      return conflictError('serviceId', `${account.name} already has an open deal for this service.`);

    const today = todayISO();
    const user = currentUser();
    const serviceName = mockStore.services.find((s) => s.id === body.serviceId)?.name ?? 'Service';
    const deal: StoredOpportunity = {
      id: `opp-${Date.now()}`,
      name: body.name?.trim() || `${account.name} – ${serviceName}`,
      accountId: account.id,
      contactId: contact.id,
      serviceId: body.serviceId,
      ownerId,
      stage: 'QUALIFIED',
      probability: body.probability ?? null,
      currency: body.currency,
      estimatedValue: body.estimatedValue,
      finalValue: null,
      exchangeRate: null,
      expectedCloseDate: body.expectedCloseDate,
      proposalDate: null,
      closedDate: null,
      lostReason: null,
      stageChangedDate: today,
      note: body.note?.trim() || null,
      createdBy: user.id,
      createdDate: today,
      updatedBy: user.id,
      updatedDate: today,
    };
    pipelineStore.deals.unshift(deal);
    addHistory(deal, null, null);
    // A deal means the account has been interviewed.
    mockStore.accounts = mockStore.accounts.map((a) => (a.id === account.id ? { ...a, stage: 'INTERVIEWED' } : a));
    return HttpResponse.json(toOpportunity(deal, today), { status: 201 });
  }),

  // PATCH /api/opportunities/:id (not the stage)
  http.patch('*/api/opportunities/:id', async ({ params, request }) => {
    await delay(200);
    const deal = pipelineStore.deals.find((d) => d.id === params.id);
    if (!deal) return notFoundError('Deal not found.');
    if (!mayManage(deal.ownerId)) return forbidden('You can only edit deals you manage.');
    const body = (await request.json()) as UpdateOpportunityDTO;
    if (!isOpenStage(deal.stage) && Object.keys(body).some((k) => k !== 'note'))
      return businessRuleError('Won and lost deals are locked. Only the note can change.');
    const errors = validateFields(body, true);
    if (errors.length) return validationError(errors);
    if (body.ownerId && body.ownerId !== deal.ownerId && !isAdmin())
      return forbidden('Only Admins can give a deal to someone else.');

    if (body.name !== undefined) deal.name = body.name?.trim() || deal.name;
    if (body.serviceId !== undefined) deal.serviceId = body.serviceId;
    if (body.currency !== undefined) deal.currency = body.currency;
    if (body.estimatedValue !== undefined) deal.estimatedValue = body.estimatedValue;
    if (body.expectedCloseDate !== undefined) deal.expectedCloseDate = body.expectedCloseDate;
    if (body.probability !== undefined) deal.probability = body.probability;
    if (body.ownerId) deal.ownerId = body.ownerId;
    if (body.note !== undefined) deal.note = body.note?.trim() || null;
    deal.updatedBy = currentUser().id;
    deal.updatedDate = todayISO();
    return HttpResponse.json(toOpportunity(deal, todayISO()));
  }),

  // POST /api/opportunities/:id/stage
  http.post('*/api/opportunities/:id/stage', async ({ params, request }) => {
    await delay(200);
    const deal = pipelineStore.deals.find((d) => d.id === params.id);
    if (!deal) return notFoundError('Deal not found.');
    if (!mayManage(deal.ownerId)) return forbidden('You can only move deals you manage.');
    const body = (await request.json()) as ChangeStageDTO;
    const today = todayISO();

    if (!OPPORTUNITY_STAGES.includes(body.stage)) return validationError([{ field: 'stage', message: 'Choose a stage.' }]);
    if (body.stage === deal.stage) return businessRuleError(`The deal is already in ${deal.stage.toLowerCase()}.`);
    const reopening = !isOpenStage(deal.stage);
    if (reopening && !isAdmin()) return forbidden('Only Admins can reopen a won or lost deal.');

    const errors: FieldValidationError[] = [];
    if (body.stage === 'WON') {
      if (!(typeof body.finalValue === 'number' && body.finalValue > 0))
        errors.push({ field: 'finalValue', message: 'Enter the final value above zero.' });
      if (!isISODate(body.closedDate)) errors.push({ field: 'closedDate', message: 'Choose the date it was signed.' });
      else if (body.closedDate > today) errors.push({ field: 'closedDate', message: "The signed date can't be in the future." });
    }
    if (body.stage === 'LOST' && !LOST_REASONS.includes(body.lostReason as LostReason))
      errors.push({ field: 'lostReason', message: 'Choose why the deal was lost.' });
    if (body.note && body.note.trim().length > OPPORTUNITY_NOTE_MAX)
      errors.push({ field: 'note', message: `Keep the note to ${OPPORTUNITY_NOTE_MAX} characters or fewer.` });
    if (errors.length) return validationError(errors);

    const from = deal.stage;
    if (reopening) {
      deal.finalValue = null;
      deal.closedDate = null;
      deal.lostReason = null;
      deal.exchangeRate = null;
    }
    deal.stage = body.stage;
    if (body.stage === 'PROPOSAL' && !deal.proposalDate) deal.proposalDate = today;
    if (body.stage === 'WON') {
      deal.finalValue = body.finalValue as number;
      deal.closedDate = body.closedDate as string;
      deal.exchangeRate = deal.currency === 'USD' ? pipelineStore.rate.usdToThb : null;
    }
    if (body.stage === 'LOST') {
      deal.lostReason = body.lostReason as LostReason;
      deal.closedDate = isISODate(body.closedDate) ? body.closedDate : today;
    }
    deal.stageChangedDate = today;
    deal.updatedBy = currentUser().id;
    deal.updatedDate = today;
    addHistory(deal, from, body.note?.trim() || null);
    return HttpResponse.json(toOpportunity(deal, today));
  }),
];

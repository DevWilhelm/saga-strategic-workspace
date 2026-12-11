import { http, HttpResponse, delay } from 'msw';
import { mockStore } from '../store';
import { businessRuleError, conflictError, notFoundError, paginate, parseSort, validationError } from './lookupHelpers';
import { can } from '../../lib/permissions';
import { addDaysISO, isISODate, todayISO } from '../../utils/dates';
import {
  closedWithin,
  daysInStage,
  effectiveProbability,
  faCommission,
  isStale,
  dealValue,
  summarize,
  weightedValue,
} from '../../features/pipeline/utils/pipelineMath';
import {
  LOST_REASONS,
  OPPORTUNITY_NAME_MAX,
  OPPORTUNITY_NOTE_MAX,
  isOpenStage,
  stagesOf,
  type ChangeStageDTO,
  type CreateOpportunityDTO,
  type LostReason,
  type Opportunity,
  type OpportunityStage,
  type PipelineBoard,
  type PipelineKind,
  type StageHistoryEntry,
  type UpdateOpportunityDTO,
} from '../../types/opportunity';
import type { AccountDeal, FieldValidationError } from '../../types/account';

// Pipeline deals (docs/pipeline-api-contract.md). Stored here, not in
// mockStore, until the OPPORTUNITY table is agreed (DL-04). Accounts,
// contacts, owners, services and industries are read from mockStore so names stay in step.

interface StoredOpportunity {
  id: string;
  pipeline: PipelineKind;
  name: string;
  accountId: string;
  contactId: string;
  businessLineId: string;
  ownerId: string;
  stage: OpportunityStage;
  probability: number | null;
  estimatedValue: number;
  finalValue: number | null;
  projectValue: number | null;
  projectFee: number | null;
  commissionPercent: number | null;
  expectedCloseDate: string | null;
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
  businessLineId: string;
  stage: OpportunityStage;
  estimatedValue: number; // USD
  closeIn: number;
  createdAgo: number;
  stageAgo: number;
  probability?: number;
  finalValue?: number;
  lostReason?: LostReason;
  note?: string;
}

const SEED_DEALS: SeedDeal[] = [
  { id: 'opp-001', contactId: 'cnt-001', businessLineId: 'bl-strategy', stage: 'PROPOSAL', estimatedValue: 105000, closeIn: 45, createdAgo: 30, stageAgo: 11, note: 'Board review in mid-December.' },
  { id: 'opp-002', contactId: 'cnt-004', businessLineId: 'bl-customized', stage: 'NEGOTIATION', estimatedValue: 380000, closeIn: 20, createdAgo: 60, stageAgo: 8, note: 'Negotiating the scope and fee.' },
  { id: 'opp-003', contactId: 'cnt-006', businessLineId: 'bl-operations', stage: 'QUALIFIED', estimatedValue: 36000, closeIn: 75, createdAgo: 9, stageAgo: 9 },
  { id: 'opp-004', contactId: 'cnt-007', businessLineId: 'bl-digital', stage: 'QUALIFIED', estimatedValue: 45000, closeIn: 60, createdAgo: 40, stageAgo: 40 },
  { id: 'opp-005', contactId: 'cnt-009', businessLineId: 'bl-operations', stage: 'QUALIFIED', estimatedValue: 27000, closeIn: 90, createdAgo: 3, stageAgo: 3, probability: 30, note: 'Warm intro from the CFO; higher chance than usual.' },
  { id: 'opp-006', contactId: 'cnt-010', businessLineId: 'bl-customized', stage: 'PROPOSAL', estimatedValue: 120000, closeIn: 30, createdAgo: 50, stageAgo: 36 },
  { id: 'opp-007', contactId: 'cnt-011', businessLineId: 'bl-strategy', stage: 'NEGOTIATION', estimatedValue: 85000, closeIn: 10, createdAgo: 70, stageAgo: 5 },
  { id: 'opp-008', contactId: 'cnt-002', businessLineId: 'bl-customized', stage: 'WON', estimatedValue: 120000, finalValue: 115000, closeIn: -12, createdAgo: 80, stageAgo: 12, note: 'Engagement letter signed.' },
  { id: 'opp-009', contactId: 'cnt-008', businessLineId: 'bl-digital', stage: 'WON', estimatedValue: 60000, finalValue: 55000, closeIn: -40, createdAgo: 95, stageAgo: 40 },
  { id: 'opp-010', contactId: 'cnt-013', businessLineId: 'bl-operations', stage: 'LOST', estimatedValue: 45000, lostReason: 'COMPETITOR', closeIn: -20, createdAgo: 60, stageAgo: 20 },
  { id: 'opp-011', contactId: 'cnt-005', businessLineId: 'bl-strategy', stage: 'LOST', estimatedValue: 30000, lostReason: 'TIMING', closeIn: -150, createdAgo: 200, stageAgo: 150 },
];

// FA deals. Early ones have no project details yet.
interface FaSeedDeal {
  id: string;
  name: string;
  contactId: string;
  stage: OpportunityStage;
  createdAgo: number;
  stageAgo: number;
  closeIn?: number;
  projectValue?: number;
  projectFee?: number;
  commissionPercent?: number;
  lostReason?: LostReason;
  note?: string;
}

const FA_SEED_DEALS: FaSeedDeal[] = [
  { id: 'fa-001', name: 'Lanna Precision – Regional Expansion', contactId: 'cnt-014', stage: 'OUTREACH', createdAgo: 4, stageAgo: 4 },
  { id: 'fa-002', name: 'Kowloon Bay Telecom – Partner Search', contactId: 'cnt-015', stage: 'OUTREACH', createdAgo: 2, stageAgo: 2 },
  { id: 'fa-003', name: 'Irrawaddy Logistics – Asset Sale', contactId: 'cnt-016', stage: 'CALL_SETUP', createdAgo: 12, stageAgo: 3, projectValue: 3000000 },
  { id: 'fa-004', name: 'Saigon Pearl – Growth Funding', contactId: 'cnt-020', stage: 'MEETING', createdAgo: 20, stageAgo: 6, closeIn: 120, projectValue: 8000000, projectFee: 160000, note: 'Our share still to be agreed.' },
  { id: 'fa-005', name: 'Siam Care – Clinic Acquisition', contactId: 'cnt-021', stage: 'MEETING', createdAgo: 25, stageAgo: 5, closeIn: 90, projectValue: 5000000, projectFee: 100000, commissionPercent: 20 },
  { id: 'fa-006', name: 'Hangang Biopharma – Series B Placement', contactId: 'cnt-004', stage: 'NEGOTIATION', createdAgo: 45, stageAgo: 8, closeIn: 30, projectValue: 5000000, projectFee: 100000, commissionPercent: 20 },
  { id: 'fa-007', name: 'Hanbit Motors – Division Sale', contactId: 'cnt-010', stage: 'NEGOTIATION', createdAgo: 70, stageAgo: 36, closeIn: 25, projectValue: 20000000, projectFee: 400000, commissionPercent: 10 },
  { id: 'fa-008', name: 'Siam Care – Hospital Group Sale', contactId: 'cnt-002', stage: 'WON', createdAgo: 80, stageAgo: 12, projectValue: 15000000, projectFee: 300000, commissionPercent: 50, note: 'Agreement signed.' },
  { id: 'fa-009', name: 'Nusantara Solar – Project Financing', contactId: 'cnt-008', stage: 'WON', createdAgo: 95, stageAgo: 40, projectValue: 6000000, projectFee: 120000, commissionPercent: 20 },
  { id: 'fa-010', name: 'Irrawaddy Logistics – Minority Stake', contactId: 'cnt-013', stage: 'LOST', createdAgo: 60, stageAgo: 20, projectValue: 4000000, lostReason: 'COMPETITOR' },
];

const buildFaSeed = (): StoredOpportunity[] => {
  const today = todayISO();
  return FA_SEED_DEALS.map((s) => {
    const contact = mockStore.contacts.find((c) => c.id === s.contactId);
    const ownerId = contact?.ownerId ?? 'usr-ploy';
    const commission = faCommission(s.projectFee, s.commissionPercent);
    return {
      id: s.id,
      pipeline: 'FA',
      name: s.name,
      accountId: contact?.companyId ?? 'acc-001',
      contactId: s.contactId,
      businessLineId: faBusinessLineId(),
      ownerId,
      stage: s.stage,
      probability: null,
      estimatedValue: commission ?? 0,
      finalValue: s.stage === 'WON' ? commission : null,
      projectValue: s.projectValue ?? null,
      projectFee: s.projectFee ?? null,
      commissionPercent: s.commissionPercent ?? null,
      expectedCloseDate: s.closeIn === undefined ? null : addDaysISO(today, s.closeIn),
      proposalDate: null,
      closedDate: isOpenStage(s.stage) ? null : addDaysISO(today, -s.stageAgo),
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

// The service whose deals live in the FA Pipeline.
const faBusinessLineId = () => mockStore.businessLines.find((b) => b.usesFaPipeline)?.id ?? 'bl-financial-ma';

const buildSeed = (): StoredOpportunity[] => {
  const today = todayISO();
  return SEED_DEALS.map((s) => {
    const contact = mockStore.contacts.find((c) => c.id === s.contactId);
    const accountId = contact?.companyId ?? 'acc-001';
    const ownerId = contact?.ownerId ?? 'usr-ploy';
    const closed = !isOpenStage(s.stage);
    return {
      id: s.id,
      pipeline: 'GENERAL',
      name: `${mockStore.accounts.find((a) => a.id === accountId)?.name ?? 'Account'} – ${
        mockStore.businessLines.find((b) => b.id === s.businessLineId)?.name ?? 'Service'
      }`,
      accountId,
      contactId: s.contactId,
      businessLineId: s.businessLineId,
      ownerId,
      stage: s.stage,
      probability: s.probability ?? null,
      estimatedValue: s.estimatedValue,
      finalValue: s.finalValue ?? null,
      projectValue: null,
      projectFee: null,
      commissionPercent: null,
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
    const firstStage = stagesOf(d.pipeline)[0];
    const created: StoredHistory = {
      id: `hist-${d.id}-1`,
      opportunityId: d.id,
      fromStage: null,
      toStage: firstStage,
      changedBy: d.createdBy,
      changedByName: userName(d.createdBy),
      changedDate: `${d.createdDate}T09:00:00`,
      note: null,
    };
    if (d.stage === firstStage) return [created];
    return [
      created,
      {
        id: `hist-${d.id}-2`,
        opportunityId: d.id,
        fromStage: firstStage,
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
};

// Tests call this so each test starts from the seed deals.
export const resetPipelineStore = () => {
  pipelineStore.deals = [...buildSeed(), ...buildFaSeed()];
  pipelineStore.history = buildHistory(pipelineStore.deals);
};
resetPipelineStore();

const managerOf = (userId: string) => mockStore.users.find((u) => u.id === userId)?.managerId ?? null;

const nextFollowUpOf = (contactId: string) =>
  mockStore.followUps
    .filter((f) => f.contactId === contactId && !f.isDone)
    .map((f) => f.dueDate)
    .sort()[0] ?? null;

const toOpportunity = (d: StoredOpportunity, today: string): Opportunity => {
  const account = mockStore.accounts.find((a) => a.id === d.accountId);
  return {
    ...d,
    accountName: account?.name ?? 'Unknown account',
    contactName: mockStore.contacts.find((c) => c.id === d.contactId)?.name ?? 'Unknown contact',
    businessLineName: mockStore.businessLines.find((b) => b.id === d.businessLineId)?.name ?? 'Unknown service',
    serviceId: account?.serviceId ?? null,
    serviceName: mockStore.services.find((s) => s.id === account?.serviceId)?.name ?? null,
    ownerName: userName(d.ownerId),
    ownerManagerId: managerOf(d.ownerId),
    dealSide: account?.dealSide ?? null,
    effectiveProbability: effectiveProbability(d),
    value: dealValue(d),
    weightedValue: weightedValue(d),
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

// Shared filters: pipeline (default GENERAL), q, ownerId (me|id), businessLineId, serviceId, accountId, contactId.
const filtered = (url: URL, today: string) => {
  const p = url.searchParams;
  const q = p.get('q')?.toLowerCase().trim() || '';
  const ownerParam = p.get('ownerId');
  const ownerId = ownerParam === 'me' ? currentUser().id : ownerParam;
  const pipeline: PipelineKind = p.get('pipeline') === 'FA' ? 'FA' : 'GENERAL';
  return pipelineStore.deals
    .filter((d) => d.pipeline === pipeline)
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

// Days back that Won/Lost deals count; null (no parameter) means all time, as in the backend.
const closedWindow = (url: URL): number | null => {
  const n = parseInt(url.searchParams.get('closedWithinDays') || '', 10);
  return Number.isFinite(n) && n > 0 ? n : null;
};

const validateFields = (
  body: Partial<CreateOpportunityDTO>,
  partial: boolean,
  pipeline: PipelineKind
): FieldValidationError[] => {
  const errors: FieldValidationError[] = [];
  const has = (k: keyof CreateOpportunityDTO) => !partial || body[k] !== undefined;
  if (!partial && !body.contactId)
    errors.push({ field: 'contactId', message: pipeline === 'FA' ? 'Choose a contact.' : 'Choose an interviewed contact.' });
  if (pipeline === 'FA') {
    if (body.projectValue != null && !(body.projectValue > 0))
      errors.push({ field: 'projectValue', message: 'Enter a project value above zero, or leave it empty.' });
    if (body.projectFee != null && !(body.projectFee > 0))
      errors.push({ field: 'projectFee', message: 'Enter a project fee above zero, or leave it empty.' });
    if (body.commissionPercent != null && !(body.commissionPercent > 0 && body.commissionPercent <= 100))
      errors.push({ field: 'commissionPercent', message: 'Enter a share from 0 to 100, or leave it empty.' });
    if (body.expectedCloseDate && !isISODate(body.expectedCloseDate))
      errors.push({ field: 'expectedCloseDate', message: 'Choose a valid date, or leave it empty.' });
  } else {
    const line = mockStore.businessLines.find((b) => b.id === body.businessLineId);
    if (has('businessLineId') && (!line || line.usesFaPipeline))
      errors.push({ field: 'businessLineId', message: 'Choose a service.' });
    if (has('estimatedValue') && !(typeof body.estimatedValue === 'number' && body.estimatedValue > 0))
      errors.push({ field: 'estimatedValue', message: 'Enter an estimated value above zero.' });
    if (has('expectedCloseDate') && !isISODate(body.expectedCloseDate))
      errors.push({ field: 'expectedCloseDate', message: 'Choose an expected close date.' });
  }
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

// The deals an account's Deals tab lists, from both pipelines.
export const accountDealsOf = (accountId: string): AccountDeal[] =>
  pipelineStore.deals
    .filter((d) => d.accountId === accountId)
    .map((d) => ({ id: d.id, accountId: d.accountId, name: d.name, stage: d.stage, value: dealValue(d) }));

export const opportunityHandlers = [
  // GET /api/opportunities/board
  http.get('*/api/opportunities/board', async ({ request }) => {
    await delay(200);
    const today = todayISO();
    const url = new URL(request.url);
    const within = closedWindow(url);
    const deals = filtered(url, today).filter((o) => isOpenStage(o.stage) || closedWithin(o, today, within));
    const board: PipelineBoard = {
      columns: stagesOf(url.searchParams.get('pipeline') === 'FA' ? 'FA' : 'GENERAL').map((stage) => {
        const items = deals
          .filter((o) => o.stage === stage)
          .sort((a, b) =>
            isOpenStage(stage)
              ? (a.expectedCloseDate ?? '9999').localeCompare(b.expectedCloseDate ?? '9999')
              : (b.closedDate ?? '').localeCompare(a.closedDate ?? '')
          );
        return {
          stage,
          count: items.length,
          value: Math.round(items.reduce((sum, o) => sum + o.value, 0)),
          weightedValue: Math.round(items.reduce((sum, o) => sum + o.weightedValue, 0)),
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
    return HttpResponse.json(summarize(filtered(url, today), today, closedWindow(url)));
  }),

  // GET /api/opportunities (paged)
  http.get('*/api/opportunities', async ({ request }) => {
    await delay(200);
    const today = todayISO();
    const url = new URL(request.url);
    const stage = url.searchParams.get('stage');
    const within = closedWindow(url);
    const sort = parseSort(
      url,
      ['expectedCloseDate', 'estimatedValue', 'name', 'stageChangedDate', 'updatedDate', 'value'],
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
    const pipeline: PipelineKind = body.pipeline === 'FA' ? 'FA' : 'GENERAL';
    const isFa = pipeline === 'FA';
    const errors = validateFields(body, false, pipeline);
    if (errors.length) return validationError(errors);

    const contact = mockStore.contacts.find((c) => c.id === body.contactId);
    if (!contact) return validationError([{ field: 'contactId', message: 'Choose a contact.' }]);
    if (!isFa && contact.stage !== 'INTERVIEWED')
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

    const businessLineId = isFa ? faBusinessLineId() : (body.businessLineId as string);
    if (
      !body.allowDuplicate &&
      pipelineStore.deals.some((d) => d.accountId === account.id && d.businessLineId === businessLineId && isOpenStage(d.stage))
    )
      return conflictError(
        isFa ? 'contactId' : 'businessLineId',
        `${account.name} already has an open ${isFa ? 'FA deal' : 'deal for this service'}.`
      );

    const startStage: OpportunityStage =
      isFa && body.stage && isOpenStage(body.stage) && stagesOf('FA').includes(body.stage) ? body.stage : stagesOf(pipeline)[0];

    const today = todayISO();
    const user = currentUser();
    const serviceName = mockStore.businessLines.find((b) => b.id === businessLineId)?.name ?? 'Service';
    const deal: StoredOpportunity = {
      id: `opp-${Date.now()}`,
      pipeline,
      name: body.name?.trim() || `${account.name} – ${serviceName}`,
      accountId: account.id,
      contactId: contact.id,
      businessLineId,
      ownerId,
      stage: startStage,
      probability: body.probability ?? null,
      estimatedValue: isFa ? (faCommission(body.projectFee, body.commissionPercent) ?? 0) : (body.estimatedValue as number),
      finalValue: null,
      projectValue: isFa ? (body.projectValue ?? null) : null,
      projectFee: isFa ? (body.projectFee ?? null) : null,
      commissionPercent: isFa ? (body.commissionPercent ?? null) : null,
      expectedCloseDate: body.expectedCloseDate ?? null,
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
    // A deal means the account has been interviewed. FA deals can start before that.
    if (!isFa) mockStore.accounts = mockStore.accounts.map((a) => (a.id === account.id ? { ...a, stage: 'INTERVIEWED' } : a));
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
    const errors = validateFields(body, true, deal.pipeline);
    if (errors.length) return validationError(errors);
    if (body.ownerId && body.ownerId !== deal.ownerId && !isAdmin())
      return forbidden('Only Admins can give a deal to someone else.');

    if (body.name !== undefined) deal.name = body.name?.trim() || deal.name;
    if (deal.pipeline === 'FA') {
      if (body.projectValue !== undefined) deal.projectValue = body.projectValue;
      if (body.projectFee !== undefined) deal.projectFee = body.projectFee;
      if (body.commissionPercent !== undefined) deal.commissionPercent = body.commissionPercent;
      if (isOpenStage(deal.stage)) deal.estimatedValue = faCommission(deal.projectFee, deal.commissionPercent) ?? 0;
    } else {
      if (body.businessLineId !== undefined) deal.businessLineId = body.businessLineId;
      if (body.estimatedValue !== undefined) deal.estimatedValue = body.estimatedValue as number;
    }
    if (body.expectedCloseDate !== undefined) deal.expectedCloseDate = body.expectedCloseDate;
    if (body.probability !== undefined) deal.probability = body.probability;
    if (body.ownerId) deal.ownerId = body.ownerId;
    if (body.note !== undefined) deal.note = body.note?.trim() || null;
    deal.updatedBy = currentUser().id;
    deal.updatedDate = todayISO();
    return HttpResponse.json(toOpportunity(deal, todayISO()));
  }),

  // DELETE /api/opportunities/:id (Won and Lost deals: Admins only)
  http.delete('*/api/opportunities/:id', async ({ params }) => {
    await delay(200);
    const deal = pipelineStore.deals.find((d) => d.id === params.id);
    if (!deal) return notFoundError('Deal not found.');
    if (!mayManage(deal.ownerId)) return forbidden('You can only delete deals you manage.');
    if (!isOpenStage(deal.stage) && !isAdmin()) return forbidden('Only Admins can delete a won or lost deal.');
    pipelineStore.deals = pipelineStore.deals.filter((d) => d.id !== deal.id);
    pipelineStore.history = pipelineStore.history.filter((h) => h.opportunityId !== deal.id);
    return new HttpResponse(null, { status: 204 });
  }),

  // POST /api/opportunities/:id/stage
  http.post('*/api/opportunities/:id/stage', async ({ params, request }) => {
    await delay(200);
    const deal = pipelineStore.deals.find((d) => d.id === params.id);
    if (!deal) return notFoundError('Deal not found.');
    if (!mayManage(deal.ownerId)) return forbidden('You can only move deals you manage.');
    const body = (await request.json()) as ChangeStageDTO;
    const today = todayISO();

    if (!stagesOf(deal.pipeline).includes(body.stage)) return validationError([{ field: 'stage', message: 'Choose a stage.' }]);
    if (body.stage === deal.stage) return businessRuleError(`The deal is already in ${deal.stage.toLowerCase()}.`);
    const reopening = !isOpenStage(deal.stage);
    if (reopening && !isAdmin()) return forbidden('Only Admins can reopen a won or lost deal.');

    const errors: FieldValidationError[] = [];
    if (body.stage === 'WON') {
      if (deal.pipeline === 'FA') {
        if (!(typeof body.projectFee === 'number' && body.projectFee > 0))
          errors.push({ field: 'projectFee', message: 'Enter the final project fee above zero.' });
        if (!(typeof body.commissionPercent === 'number' && body.commissionPercent > 0 && body.commissionPercent <= 100))
          errors.push({ field: 'commissionPercent', message: 'Enter the final share from 0 to 100.' });
      } else if (!(typeof body.finalValue === 'number' && body.finalValue > 0))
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
    }
    deal.stage = body.stage;
    if (body.stage === 'PROPOSAL' && !deal.proposalDate) deal.proposalDate = today;
    if (body.stage === 'WON') {
      if (deal.pipeline === 'FA') {
        deal.projectFee = body.projectFee as number;
        deal.commissionPercent = body.commissionPercent as number;
        deal.estimatedValue = faCommission(deal.projectFee, deal.commissionPercent) as number;
        deal.finalValue = deal.estimatedValue;
      } else {
        deal.finalValue = body.finalValue as number;
      }
      deal.closedDate = body.closedDate as string;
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

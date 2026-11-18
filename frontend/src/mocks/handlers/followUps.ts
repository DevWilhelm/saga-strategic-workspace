import { http, HttpResponse, delay } from 'msw';
import { mockStore, INITIAL_CONTACTS, INITIAL_FOLLOW_UPS } from '../store';
import { paginate, parseSort } from './lookupHelpers';
import { addDaysISO, todayISO } from '../../utils/dates';
import type { FollowUp } from '../../types/contact';
import type { ContactOption, FollowUpCounts, FollowUpRecord, FollowUpState } from '../../types/followUp';

// Read-only, cross-contact views for the Follow-ups page. Writes go through
// Bside's follow-up endpoints in handlers/contacts.ts, which work on the same
// mockStore.followUps, so both screens always show the same data.

const stateOf = (f: FollowUp, today: string): FollowUpState => {
  if (f.isDone) return 'done';
  if (f.dueDate < today) return 'overdue';
  if (f.dueDate === today) return 'today';
  if (f.dueDate <= addDaysISO(today, 7)) return 'week';
  return 'upcoming';
};

const managerOf = (userId: string) => mockStore.users.find((u) => u.id === userId)?.managerId ?? null;

const toRecord = (f: FollowUp, today: string): FollowUpRecord => {
  const contact = mockStore.contacts.find((c) => c.id === f.contactId);
  const company = contact ? mockStore.accounts.find((a) => a.id === contact.companyId) : undefined;
  const owner = mockStore.users.find((u) => u.id === f.ownerId);
  return {
    ...f,
    contactName: contact?.name ?? 'Unknown contact',
    companyId: company?.id ?? null,
    companyName: company?.name ?? null,
    ownerName: owner?.name ?? f.ownerName ?? 'Unassigned',
    contactOwnerId: contact?.ownerId ?? f.ownerId,
    contactOwnerManagerId: contact ? contact.ownerManagerId ?? managerOf(contact.ownerId) : null,
    state: stateOf(f, today),
  };
};

const resolveOwnerFilter = (ownerId: string | null) =>
  ownerId === 'me' ? mockStore.getCurrentMockUser().id : ownerId;

// Tests call this so each test starts from the seed contacts and follow-ups.
export const resetFollowUpStore = () => {
  mockStore.contacts = INITIAL_CONTACTS.map((c) => ({ ...c }));
  mockStore.followUps = INITIAL_FOLLOW_UPS.map((f) => ({ ...f }));
};

export const followUpHandlers = [
  // GET /api/contacts/options (open contacts, for the follow-up form).
  // Registered before Bside's GET /api/contacts/:id so "options" isn't read as an id.
  http.get('*/api/contacts/options', async () => {
    await delay(100);
    const options: ContactOption[] = mockStore.contacts
      .filter((c) => !c.isClosed)
      .map((c) => ({
        id: c.id,
        name: c.name,
        companyId: c.companyId,
        companyName: mockStore.accounts.find((a) => a.id === c.companyId)?.name ?? null,
        companyStatus: mockStore.accounts.find((a) => a.id === c.companyId)?.status,
        stage: c.stage,
        ownerId: c.ownerId,
        ownerManagerId: c.ownerManagerId ?? managerOf(c.ownerId),
      }))
      .sort((a, b) => a.name.localeCompare(b.name));
    return HttpResponse.json(options);
  }),

  // GET /api/follow-ups/counts?ownerId=
  http.get('*/api/follow-ups/counts', async ({ request }) => {
    await delay(100);
    const today = todayISO();
    const ownerId = resolveOwnerFilter(new URL(request.url).searchParams.get('ownerId'));
    const counts: FollowUpCounts = { overdue: 0, today: 0, week: 0, upcoming: 0, done: 0, all: 0 };
    mockStore.followUps
      .filter((f) => !ownerId || f.ownerId === ownerId)
      .forEach((f) => {
        const state = stateOf(f, today);
        counts[state] += 1;
        if (state !== 'done') counts.all += 1;
      });
    return HttpResponse.json(counts);
  }),

  // GET /api/follow-ups?q=&state=&ownerId=&page=&size=&sort=dueDate,asc
  http.get('*/api/follow-ups', async ({ request }) => {
    await delay(250);
    const today = todayISO();
    const url = new URL(request.url);
    const q = url.searchParams.get('q')?.toLowerCase() || '';
    const state = url.searchParams.get('state');
    const ownerId = resolveOwnerFilter(url.searchParams.get('ownerId'));
    const sort = parseSort(url, ['dueDate', 'contactName', 'ownerName'], 'dueDate');

    const items = mockStore.followUps
      .map((f) => toRecord(f, today))
      .filter((f) => !ownerId || f.ownerId === ownerId)
      // No state: open follow-ups only. 'done': completed ones.
      .filter((f) => (state ? f.state === state : !f.isDone))
      .filter(
        (f) =>
          !q ||
          f.action.toLowerCase().includes(q) ||
          f.contactName.toLowerCase().includes(q) ||
          (f.companyName ?? '').toLowerCase().includes(q)
      )
      .sort((a, b) => {
        const key = sort.field as 'dueDate' | 'contactName' | 'ownerName';
        const result = a[key].localeCompare(b[key]) || a.dueDate.localeCompare(b.dueDate);
        return sort.desc ? -result : result;
      });

    return HttpResponse.json(paginate(items, url));
  }),
];

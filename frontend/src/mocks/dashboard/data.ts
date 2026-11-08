import { mockStore } from '../store';
import type {
  Account,
  Contact,
  DashboardKpis,
  FollowUpDTO,
  FunnelStage,
  OwnerOption,
} from '../../types/dashboard';

// The Dashboard reads the same records as the rest of the mock CRM, so every
// number and name on it can be found on the Accounts, Contacts and Follow-ups pages.

const ownersWithAccounts = () => new Set(mockStore.accounts.map((a) => a.ownerId));

export const getOwners = (): OwnerOption[] =>
  mockStore.users.filter((u) => ownersWithAccounts().has(u.id)).map((u) => ({ id: u.id, name: u.name }));

export const getBusinessLines = (): string[] => [
  'All services',
  ...mockStore.businessLines.filter((b) => b.status === 'ACTIVE').map((b) => b.name),
];

export const getCountries = (): string[] =>
  [...new Set(mockStore.accounts.map((a) => a.country).filter((c): c is string => !!c))].sort();

export const getDashboardAccounts = (): Account[] =>
  mockStore.accounts.map((a) => ({
    id: a.id,
    name: a.name,
    country: a.country ?? '',
    tier: a.tier,
    deal_side: a.dealSide ?? '',
    owner_id: a.ownerId,
    owner_name: mockStore.users.find((u) => u.id === a.ownerId)?.name,
    category: mockStore.businessLines.find((b) => b.id === a.businessLineId)?.name ?? '',
    updated_at: a.updatedDate,
  }));

export const getDashboardContacts = (): Contact[] =>
  mockStore.contacts.map((c) => ({
    id: c.id,
    name: c.name,
    company_id: c.companyId,
    company_name: mockStore.accounts.find((a) => a.id === c.companyId)?.name,
    tier: c.tier,
    relationship_status: c.relationshipStatus ?? 'COLD',
    next_step: c.nextStep ?? '',
    is_closed: c.isClosed,
    title: c.targetRole ?? undefined,
    email: c.email ?? undefined,
    stage: c.stage,
  }));

export const formatLocalDate = (d: Date): string => {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
};

// Open follow-ups due this week or earlier.
export const getEnrichedFollowUps = (): FollowUpDTO[] => {
  const now = new Date();
  const todayStr = formatLocalDate(now);
  const weekEndStr = formatLocalDate(new Date(now.getFullYear(), now.getMonth(), now.getDate() + 7));

  return mockStore.followUps
    .filter((f) => !f.isDone && f.dueDate <= weekEndStr)
    .map((f): FollowUpDTO => {
      const contact = mockStore.contacts.find((c) => c.id === f.contactId);
      const company = mockStore.accounts.find((a) => a.id === contact?.companyId);
      return {
        id: f.id,
        contact_id: f.contactId,
        contact_name: contact?.name ?? 'Unknown Contact',
        company_id: contact?.companyId ?? '',
        company_name: company?.name ?? 'Independent',
        action: f.action,
        due_date: f.dueDate,
        last_contacted_date: f.lastContactedDate ?? '',
        owner_id: f.ownerId,
        status_category: f.dueDate < todayStr ? 'OVERDUE' : f.dueDate === todayStr ? 'TODAY' : 'THIS_WEEK',
      };
    })
    .sort((a, b) => a.due_date.localeCompare(b.due_date) || a.contact_name.localeCompare(b.contact_name));
};

export function computeDashboardMetrics(
  accounts: Account[],
  contacts: Contact[],
  followUps: FollowUpDTO[]
): { kpis: DashboardKpis; funnel: FunnelStage[] } {
  const totalAccounts = accounts.length;
  const peopleNamed = contacts.length;
  // A meeting is a contact who has been interviewed.
  const meetings = contacts.filter((c) => c.stage === 'INTERVIEWED').length;

  // The CRM doesn't record Connected or Messaged yet, so these two are estimates
  // between all contacts and meetings. Only To contact and Meetings are real counts.
  const toContact = peopleNamed;
  const messaged = Math.max(meetings, Math.round(toContact * 0.44));
  const connected = Math.max(messaged, Math.round(toContact * 0.72));

  const percentage = (count: number) => (toContact > 0 ? Math.round((count / toContact) * 100) : 0);
  const funnel: FunnelStage[] = [
    { stage: 'TO_CONTACT', label: 'To contact', count: toContact, percentage: 100 },
    { stage: 'CONNECTED', label: 'Connected', count: connected, percentage: percentage(connected) },
    { stage: 'MESSAGED', label: 'Messaged', count: messaged, percentage: percentage(messaged) },
    { stage: 'MEETINGS', label: 'Meetings', count: meetings, percentage: percentage(meetings) },
  ];

  const overdueCount = followUps.filter((f) => f.status_category === 'OVERDUE').length;
  const kpis: DashboardKpis = { totalAccounts, peopleNamed, meetings, overdueCount };

  return { kpis, funnel };
}

import { describe, expect, it } from 'vitest';
import { mockStore } from '../store';
import { accountDealsOf, pipelineStore } from '../handlers/opportunities';
import { getBusinessLines, getDashboardAccounts, getDashboardContacts, getEnrichedFollowUps, getOwners } from '../dashboard/data';
import { can } from '../../lib/permissions';
import { isOpenStage } from '../../types/opportunity';

// The mock data has to follow the same rules as the CRM, so testing by hand never
// hits a record the real screens couldn't have produced.

const { accounts, contacts, followUps, users, businessLines, services, categories, subCategories, notes } = mockStore;
const accountOf = (id: string) => accounts.find((a) => a.id === id);
const contactOf = (id: string) => contacts.find((c) => c.id === id);
const userOf = (id: string) => users.find((u) => u.id === id);
const lineOf = (id: string) => businessLines.find((b) => b.id === id);
const ids = (rows: { id: string }[]) => rows.map((r) => r.id);

// What the Add deal forms list: open contacts on active accounts this user may manage.
const addDealContacts = (userId: string) => {
  const user = userOf(userId);
  return contacts.filter(
    (c) =>
      !c.isClosed &&
      accountOf(c.companyId)?.status === 'ACTIVE' &&
      can('opportunity.manage', { ownerId: c.ownerId, ownerManagerId: userOf(c.ownerId)?.managerId ?? null }, user)
  );
};

describe('mock data', () => {
  describe('the client website, sagasiaconsulting.com', () => {
    it('sets the services', () => {
      expect(businessLines.map((b) => b.name)).toEqual([
        'Strategy & Growth',
        'Financial / M&A',
        'Digital Transformation',
        'Operational Transformation',
        'Customized Services',
      ]);
    });

    it('sets the industries: its six key ones, then the others on its Contact form', () => {
      expect(services.map((s) => s.name)).toEqual([
        'Healthcare & Life Sciences',
        'Consumer & Retail',
        'Energy & Renewables',
        'Automotive & Mobility',
        'Industrials & Manufacturing',
        'Technology, Media & Telecommunications',
        'Logistics & Transportation',
        'Financial Services & Investment',
        'Infrastructure & Utilities',
        'Natural Resources & Materials',
      ]);
    });

    it('sets the six markets, for accounts and contacts alike', () => {
      const markets = ['Hong Kong', 'Thailand', 'Vietnam', 'Indonesia', 'Myanmar', 'South Korea'];
      expect(mockStore.countries).toEqual(markets);
      expect(ids(accounts.filter((a) => !markets.includes(a.country as string)))).toEqual([]);
      expect(ids(contacts.filter((c) => c.country !== accountOf(c.companyId)?.country))).toEqual([]);
      markets.forEach((m) => expect(accounts.filter((a) => a.country === m).length).toBeGreaterThanOrEqual(15));
    });

    it('is covered: every service, industry and category has accounts', () => {
      businessLines.forEach((b) => expect(accounts.some((a) => a.businessLineId === b.id)).toBe(true));
      services.forEach((s) => expect(accounts.some((a) => a.serviceId === s.id)).toBe(true));
      categories.forEach((c) => expect(accounts.some((a) => a.categoryId === c.id)).toBe(true));
    });

    it('mixes well, so every filter has something to show', () => {
      mockStore.countries.forEach((m) => {
        const inMarket = accounts.filter((a) => a.country === m);
        expect(inMarket.filter((a) => a.stage === 'INTERVIEWED').length).toBeGreaterThanOrEqual(3);
        expect(inMarket.filter((a) => a.stage === 'PRELIMINARY').length).toBeGreaterThanOrEqual(3);
        expect(new Set(inMarket.map((a) => a.ownerId)).size).toBeGreaterThanOrEqual(4);
        expect(new Set(inMarket.map((a) => a.serviceId)).size).toBeGreaterThanOrEqual(4);
      });
      getOwners().forEach((o) => {
        expect(new Set(accounts.filter((a) => a.ownerId === o.id).map((a) => a.businessLineId)).size).toBeGreaterThanOrEqual(3);
      });
      // The newest accounts, the first page anyone sees, aren't all one market or owner.
      const newest = [...accounts].sort((a, b) => b.updatedDate.localeCompare(a.updatedDate)).slice(0, 10);
      expect(new Set(newest.map((a) => a.country)).size).toBeGreaterThanOrEqual(3);
      expect(new Set(newest.map((a) => a.ownerId)).size).toBeGreaterThanOrEqual(3);
    });

    it('uses invented companies and people, with example.com addresses', () => {
      expect(new Set(accounts.map((a) => a.name)).size).toBe(accounts.length);
      expect(new Set(contacts.map((c) => c.name)).size).toBe(contacts.length);
      expect(ids(accounts.filter((a) => !a.websiteUrl?.endsWith('.example.com')))).toEqual([]);
      expect(ids(contacts.filter((c) => !c.email?.endsWith('.example.com')))).toEqual([]);
      // The company's own leadership team isn't test data.
      expect(contacts.filter((c) => /Shin Thant Aung|Henry Win|Jung Sun|JS Seo/.test(c.name))).toEqual([]);
    });
  });

  describe('accounts', () => {
    it('point at records that exist', () => {
      expect(ids(accounts.filter((a) => userOf(a.ownerId)?.status !== 'ACTIVE'))).toEqual([]);
      expect(ids(accounts.filter((a) => lineOf(a.businessLineId as string)?.status !== 'ACTIVE'))).toEqual([]);
      expect(ids(accounts.filter((a) => !services.some((s) => s.id === a.serviceId)))).toEqual([]);
      expect(ids(accounts.filter((a) => !categories.some((c) => c.id === a.categoryId)))).toEqual([]);
      expect(
        ids(accounts.filter((a) => a.subCategoryId && subCategories.find((s) => s.id === a.subCategoryId)?.categoryId !== a.categoryId))
      ).toEqual([]);
    });

    it('have a deal side only when their service uses one', () => {
      expect(ids(accounts.filter((a) => !!lineOf(a.businessLineId as string)?.hasDealSide !== !!a.dealSide))).toEqual([]);
      expect(ids(accounts.filter((a) => a.businessLine?.name !== lineOf(a.businessLineId as string)?.name))).toEqual([]);
    });

    it('all have a contact, and are Interviewed exactly when one of them is', () => {
      const contactsOf = (id: string) => contacts.filter((c) => c.companyId === id);
      expect(ids(accounts.filter((a) => contactsOf(a.id).length === 0))).toEqual([]);
      expect(
        ids(accounts.filter((a) => (a.stage === 'INTERVIEWED') !== contactsOf(a.id).some((c) => c.stage === 'INTERVIEWED')))
      ).toEqual([]);
    });

    it('include inactive ones to test with', () => {
      expect(accounts.filter((a) => a.status === 'INACTIVE').length).toBeGreaterThan(0);
    });
  });

  describe('contacts', () => {
    it('point at real accounts and owners, with the account’s name', () => {
      expect(ids(contacts.filter((c) => !accountOf(c.companyId)))).toEqual([]);
      expect(ids(contacts.filter((c) => !userOf(c.ownerId)))).toEqual([]);
      expect(ids(contacts.filter((c) => c.companyName !== accountOf(c.companyId)?.name))).toEqual([]);
      expect(ids(contacts.filter((c) => c.ownerName !== userOf(c.ownerId)?.name))).toEqual([]);
    });

    it('have an interview date exactly when interviewed, and are closed exactly when inactive', () => {
      expect(ids(contacts.filter((c) => (c.stage === 'INTERVIEWED') !== !!c.interviewDate))).toEqual([]);
      expect(ids(contacts.filter((c) => c.isClosed !== (c.status !== 'ACTIVE')))).toEqual([]);
    });

    it('show the follow-ups they really have', () => {
      contacts.forEach((c) => {
        const mine = followUps.filter((f) => f.contactId === c.id);
        expect(c.followUpCount).toBe(mine.length);
        expect(c.nextFollowUpDate ?? null).toBe(mine.filter((f) => !f.isDone).map((f) => f.dueDate).sort()[0] ?? null);
      });
    });

    it('have unique ids and emails', () => {
      expect(new Set(ids(contacts)).size).toBe(contacts.length);
      expect(new Set(contacts.map((c) => c.email)).size).toBe(contacts.length);
    });
  });

  describe('Add deal lists', () => {
    // Leave-only users (SPEC.md, section 10) can't add deals, so they need no contacts.
    const activeUsers = users.filter((u) => u.status === 'ACTIVE' && u.crmAccess !== false);

    it.each(activeUsers.map((u) => [u.name, u.id]))('give %s plenty of contacts to test with', (_name, userId) => {
      const list = addDealContacts(userId);
      // The FA Pipeline lists all of them; the current Pipeline only the interviewed ones.
      expect(list.length).toBeGreaterThanOrEqual(10);
      expect(list.filter((c) => c.stage === 'INTERVIEWED').length).toBeGreaterThanOrEqual(5);
      expect(list.filter((c) => c.stage === 'PRELIMINARY').length).toBeGreaterThanOrEqual(5);
    });
  });

  describe('follow-ups and notes', () => {
    it('belong to real contacts and their owners', () => {
      expect(ids(followUps.filter((f) => !contactOf(f.contactId)))).toEqual([]);
      expect(ids(followUps.filter((f) => contactOf(f.contactId)?.ownerId !== f.ownerId))).toEqual([]);
      expect(ids(followUps.filter((f) => !f.isDone && contactOf(f.contactId)?.isClosed))).toEqual([]);
      expect(ids(notes.filter((n) => !accountOf(n.accountId)))).toEqual([]);
      expect(notes.filter((n) => !users.some((u) => u.name === n.authorName))).toEqual([]);
    });
  });

  describe('pipeline deals', () => {
    const general = pipelineStore.deals.filter((d) => d.pipeline === 'GENERAL');
    const fa = pipelineStore.deals.filter((d) => d.pipeline === 'FA');

    it('belong to a real contact, its account and its owner', () => {
      expect(ids(pipelineStore.deals.filter((d) => contactOf(d.contactId)?.companyId !== d.accountId))).toEqual([]);
      expect(ids(pipelineStore.deals.filter((d) => contactOf(d.contactId)?.ownerId !== d.ownerId))).toEqual([]);
    });

    it('are on active accounts while open', () => {
      expect(ids(pipelineStore.deals.filter((d) => isOpenStage(d.stage) && accountOf(d.accountId)?.status !== 'ACTIVE'))).toEqual([]);
    });

    it('in the current Pipeline come from interviewed contacts, on other services', () => {
      expect(ids(general.filter((d) => contactOf(d.contactId)?.stage !== 'INTERVIEWED'))).toEqual([]);
      expect(ids(general.filter((d) => lineOf(d.businessLineId)?.usesFaPipeline))).toEqual([]);
    });

    it('in the FA Pipeline are for Financial / M&A accounts, with contacts that fit the stage', () => {
      expect(ids(fa.filter((d) => !lineOf(d.businessLineId)?.usesFaPipeline))).toEqual([]);
      expect(ids(fa.filter((d) => !lineOf(accountOf(d.accountId)?.businessLineId as string)?.usesFaPipeline))).toEqual([]);
      const early = ['OUTREACH', 'CALL_SETUP'];
      expect(ids(fa.filter((d) => early.includes(d.stage) !== (contactOf(d.contactId)?.stage === 'PRELIMINARY')))).toEqual([]);
    });

    it('show on their account’s Deals tab', () => {
      const deal = pipelineStore.deals[0];
      expect(accountDealsOf(deal.accountId).map((d) => d.id)).toContain(deal.id);
    });
  });

  describe('Dashboard', () => {
    it('counts the same records as the rest of the CRM', () => {
      expect(getDashboardAccounts()).toHaveLength(accounts.length);
      expect(getDashboardContacts()).toHaveLength(contacts.length);
      expect(ids(getDashboardAccounts().filter((a) => !accountOf(a.id)))).toEqual([]);
      expect(ids(getEnrichedFollowUps().filter((f) => !followUps.some((x) => x.id === f.id)))).toEqual([]);
    });

    it('only names real owners and services', () => {
      expect(ids(getOwners().filter((o) => !userOf(o.id)))).toEqual([]);
      expect(getBusinessLines().slice(1)).toEqual(businessLines.filter((b) => b.status === 'ACTIVE').map((b) => b.name));
    });
  });
});

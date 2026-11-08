import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { handlers } from '../handlers';
import { mockStore } from '../store';
import { accountDealsOf, pipelineStore, resetPipelineStore } from '../handlers/opportunities';
import { unlinkFilesFromAccount } from '../handlers/files';
import { resetLookupStore } from '../handlers/lookupHelpers';
import { AuthProvider } from '../../context/AuthContext';
import { AccountListPage } from '../../features/accounts/pages/AccountListPage';
import { AccountDetailPage } from '../../features/accounts/pages/AccountDetailPage';
import { BusinessLineListPage } from '../../features/business-lines/pages/BusinessLineListPage';
import { CategoryListPage } from '../../features/categories/pages/CategoryListPage';
import { ServiceListPage } from '../../features/services/pages/ServiceListPage';
import { SubCategoryListPage } from '../../features/sub-categories/pages/SubCategoryListPage';
import { FollowUpListPage } from '../../features/follow-ups/pages/FollowUpListPage';
import { PipelinePage } from '../../features/pipeline/pages/PipelinePage';
import { apiClient } from '../../api/client';
import { accountsApi } from '../../api/accountsApi';
import { businessLinesApi } from '../../api/businessLinesApi';
import { categoriesApi } from '../../api/categoriesApi';
import { contactsApi } from '../../api/contactsApi';
import { filesApi } from '../../api/filesApi';
import { getApiErrorInfo } from '../../api/errors';
import { opportunitiesApi } from '../../api/opportunitiesApi';
import { servicesApi } from '../../api/servicesApi';
import { subCategoriesApi } from '../../api/subCategoriesApi';
import { createMswAdapter } from '../../test/mswAdapter';

const originalAdapter = apiClient.defaults.adapter;
const failure = (call: Promise<unknown>) => call.then(() => null, (e) => getApiErrorInfo(e));

const signInAs = (userId: string) => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const renderPage = (page: React.ReactElement) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter>{page}</MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

// An account nothing depends on, as if just created.
const addEmptyAccount = (name = 'Lamma Test Trading') => {
  const account = { ...mockStore.accounts[0], id: 'acc-empty', name, updatedDate: '2099-01-01' };
  mockStore.accounts = [account, ...mockStore.accounts];
  return account;
};

const confirm = async (dialogName: string, button: string) => {
  const user = userEvent.setup();
  const dialog = await screen.findByRole('dialog', { name: dialogName });
  await user.click(within(dialog).getByRole('button', { name: button }));
};

describe('delete rules', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(handlers);
    mockStore.reset();
    resetLookupStore();
    resetPipelineStore();
    signInAs('usr-ploy'); // ADMIN, manager of Danai (usr-1)
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  describe('accounts', () => {
    it('are refused while they have contacts or deals, saying why', async () => {
      const error = await failure(accountsApi.deleteAccount('acc-001'));
      expect(error?.status).toBe(409);
      expect(error?.message).toMatch(/Siam Care still has \d+ contacts and \d+ deals/);
      expect(mockStore.accounts.some((a) => a.id === 'acc-001')).toBe(true);
    });

    it('delete when empty, along with their notes', async () => {
      addEmptyAccount();
      mockStore.notes = [{ id: 'note-x', accountId: 'acc-empty', authorName: 'Ploy S.', createdDate: '2026-11-01', text: 'x' }, ...mockStore.notes];

      await accountsApi.deleteAccount('acc-empty');

      expect(mockStore.accounts.some((a) => a.id === 'acc-empty')).toBe(false);
      expect(mockStore.notes.some((n) => n.accountId === 'acc-empty')).toBe(false);
    });

    it('are only for Admins', async () => {
      addEmptyAccount();
      signInAs('usr-1');
      expect((await failure(accountsApi.deleteAccount('acc-empty')))?.status).toBe(403);
    });

    it('keep their files, no longer linked', async () => {
      const before = await filesApi.getFiles({ q: 'Research Vol 02' });
      expect(before.content[0].accountId).toBe('acc-001');
      unlinkFilesFromAccount('acc-001');
      const after = await filesApi.getFiles({ q: 'Research Vol 02' });
      expect(after.content[0]).toMatchObject({ accountId: null, accountName: null, contactName: null });
    });

    it('show the button to Admins only, and explain a refusal', async () => {
      const user = userEvent.setup();
      renderPage(<AccountListPage />);
      const [button] = await screen.findAllByRole('button', { name: /^Delete / }, { timeout: 3000 });

      await user.click(button);
      await confirm('Delete account?', 'Delete Account');

      const blocked = await screen.findByRole('dialog', { name: "Can't delete this account" });
      expect(blocked).toHaveTextContent(/still has \d+ contact/);
    });

    it('hide the button from Members', async () => {
      signInAs('usr-1');
      renderPage(<AccountListPage />);
      await screen.findAllByRole('link', { name: /^View details for/ }, { timeout: 3000 });
      expect(screen.queryByRole('button', { name: /^Delete / })).not.toBeInTheDocument();
    });

    it('delete an empty one from the list', async () => {
      const user = userEvent.setup();
      addEmptyAccount();
      renderPage(<AccountListPage />);

      await user.click(await screen.findByRole('button', { name: 'Delete Lamma Test Trading' }, { timeout: 3000 }));
      await confirm('Delete account?', 'Delete Account');

      expect(await screen.findByText('Account "Lamma Test Trading" was deleted.')).toBeInTheDocument();
      await waitFor(() => expect(screen.queryByRole('button', { name: 'Delete Lamma Test Trading' })).not.toBeInTheDocument());
    });
    it('delete from the detail page, then return to the list', async () => {
      const user = userEvent.setup();
      addEmptyAccount();
      render(
        <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
          <AuthProvider>
            <MemoryRouter initialEntries={['/accounts/acc-empty']}>
              <Routes>
                <Route path="/accounts" element={<p>Accounts list</p>} />
                <Route path="/accounts/:id" element={<AccountDetailPage />} />
              </Routes>
            </MemoryRouter>
          </AuthProvider>
        </QueryClientProvider>
      );

      await user.click(await screen.findByRole('button', { name: 'Delete' }));
      await confirm('Delete account?', 'Delete Account');

      expect(await screen.findByText('Accounts list')).toBeInTheDocument();
      expect(mockStore.accounts.some((a) => a.id === 'acc-empty')).toBe(false);
    });
  });

  describe('deals', () => {
    it('delete with their history, and leave the totals and the account’s Deals tab', async () => {
      const before = await opportunitiesApi.getSummary({});
      await opportunitiesApi.deleteOpportunity('opp-001'); // Ploy's open $105,000 deal

      expect(pipelineStore.deals.some((d) => d.id === 'opp-001')).toBe(false);
      expect(pipelineStore.history.some((h) => h.opportunityId === 'opp-001')).toBe(false);
      expect(accountDealsOf('acc-001').some((d) => d.id === 'opp-001')).toBe(false);
      expect((await opportunitiesApi.getSummary({})).pipelineValue).toBe(before.pipelineValue - 105_000);
    });

    it('can be deleted by a Member while open and theirs, but not once closed or someone else’s', async () => {
      signInAs('usr-1');
      expect((await failure(opportunitiesApi.deleteOpportunity('opp-001')))?.status).toBe(403); // Ploy's
      const closed = await failure(opportunitiesApi.deleteOpportunity('opp-011')); // Danai's Lost deal
      expect(closed?.status).toBe(403);
      expect(closed?.message).toMatch(/only admins/i);
      await opportunitiesApi.deleteOpportunity('opp-002'); // Danai's open deal
      expect(pipelineStore.deals.some((d) => d.id === 'opp-002')).toBe(false);
    });

    it('can be deleted by an Admin when Won, and work the same in the FA Pipeline', async () => {
      await opportunitiesApi.deleteOpportunity('opp-008');
      await opportunitiesApi.deleteOpportunity('fa-008');
      const summary = await opportunitiesApi.getSummary({ pipeline: 'FA' });
      expect(summary.wonCount).toBe(1);
      expect(pipelineStore.deals.some((d) => d.id === 'fa-008')).toBe(false);
    });

    it('delete from a card, warning when the deal is Won', async () => {
      const user = userEvent.setup();
      renderPage(<PipelinePage />);

      await user.click(await screen.findByRole('button', { name: 'Delete Siam Care – Customized Services' }, { timeout: 3000 }));
      const dialog = await screen.findByRole('dialog', { name: 'Delete deal?' });
      expect(dialog).toHaveTextContent('win rate and totals will change');
      await user.click(within(dialog).getByRole('button', { name: 'Delete Deal' }));

      expect(await screen.findByText('Siam Care – Customized Services was deleted.')).toBeInTheDocument();
    });

    it('offer Members the button on their open deals only', async () => {
      signInAs('usr-1');
      renderPage(<PipelinePage />);
      await screen.findByRole('button', { name: 'Delete Hangang Biopharma – Customized Services' }, { timeout: 3000 });
      expect(screen.queryByRole('button', { name: /Delete Siam Care/ })).not.toBeInTheDocument();
    });

    it('also delete from the FA Pipeline board', async () => {
      const user = userEvent.setup();
      renderPage(<PipelinePage pipeline="FA" />);

      await user.click(await screen.findByRole('button', { name: 'Delete Siam Care – Clinic Acquisition' }, { timeout: 3000 }));
      await confirm('Delete deal?', 'Delete Deal');

      expect(await screen.findByText('Siam Care – Clinic Acquisition was deleted.')).toBeInTheDocument();
    });
  });

  describe('contacts', () => {
    it('are refused while they have deals, so no deal loses its contact', async () => {
      const error = await failure(contactsApi.deleteContact('cnt-001'));
      expect(error?.status).toBe(409);
      expect(error?.message).toMatch(/has \d+ deals?/);
    });

    it('delete with their follow-ups when they have no deals', async () => {
      await contactsApi.deleteContact('cnt-018'); // David's contact, in Ploy's team, with no deals
      expect(mockStore.contacts.some((c) => c.id === 'cnt-018')).toBe(false);
      expect(mockStore.followUps.some((f) => f.contactId === 'cnt-018')).toBe(false);
    });
  });

  describe('follow-ups', () => {
    it('can be deleted by a manager for their team, not by another Member', async () => {
      const danais = mockStore.followUps.find((f) => f.ownerId === 'usr-1' && !f.isDone);
      const another = mockStore.followUps.find((f) => f.ownerId === 'usr-2' && !f.isDone);

      signInAs('usr-1');
      expect((await failure(contactsApi.deleteFollowUp(another!.id)))?.status).toBe(403);

      signInAs('usr-ploy');
      await contactsApi.deleteFollowUp(danais!.id);
      expect(mockStore.followUps.some((f) => f.id === danais!.id)).toBe(false);
    });

    it('delete from the Follow-ups page', async () => {
      const user = userEvent.setup();
      const mine = mockStore.followUps.find((f) => f.ownerId === 'usr-ploy' && !f.isDone);
      renderPage(<FollowUpListPage />);

      await user.click(await screen.findByRole('button', { name: `Delete ${mine!.action}` }, { timeout: 3000 }));
      await confirm('Delete follow-up?', 'Delete Follow-up');

      expect(await screen.findByText(`Follow-up "${mine!.action}" was deleted.`)).toBeInTheDocument();
    });
  });

  // The same rule in all four: deactivate first, and only when nothing uses it.
  describe('categories, sub-categories, services and industries', () => {
    const inactive = <T extends { id: string }>(rows: T[], id: string) =>
      rows.map((r) => (r.id === id ? { ...r, status: 'INACTIVE' as const } : r));

    it('are refused while active, whatever uses them, saying to deactivate first', async () => {
      mockStore.categories = [...mockStore.categories, { id: 'cat-new', name: 'Unused' }];
      mockStore.subCategories = [...mockStore.subCategories, { id: 'sub-new', categoryId: 'cat-investor', name: 'Unused sub' }];
      mockStore.services = [...mockStore.services, { id: 'srv-new', name: 'Unused industry' }];
      mockStore.businessLines = [{ ...mockStore.businessLines[0], id: 'bl-new', name: 'Unused service', usesFaPipeline: false }, ...mockStore.businessLines];

      const errors = await Promise.all([
        failure(categoriesApi.deleteCategory('cat-new')),
        failure(subCategoriesApi.deleteSubCategory('sub-new')),
        failure(servicesApi.deleteService('srv-new')),
        failure(businessLinesApi.deleteBusinessLine('bl-new')),
      ]);
      for (const error of errors) {
        expect(error?.status).toBe(409);
        expect(error?.message).toMatch(/is still active\. Deactivate it first, then delete it\./);
      }
      expect(mockStore.categories.some((c) => c.id === 'cat-new')).toBe(true);
      expect(mockStore.businessLines.some((b) => b.id === 'bl-new')).toBe(true);
    });

    it('are refused when inactive but still in use, saying what uses them', async () => {
      mockStore.categories = inactive(mockStore.categories, 'cat-investor');
      mockStore.subCategories = inactive(mockStore.subCategories, 'sub-listed');
      mockStore.services = inactive(mockStore.services, 'srv-healthcare');
      mockStore.businessLines = inactive(mockStore.businessLines, 'bl-strategy');

      expect((await failure(categoriesApi.deleteCategory('cat-investor')))?.message).toMatch(/Investor is used by \d+ accounts and 2 sub-categories/);
      expect((await failure(subCategoriesApi.deleteSubCategory('sub-listed')))?.message).toMatch(/Listed group is used by \d+ accounts?/);
      expect((await failure(servicesApi.deleteService('srv-healthcare')))?.message).toMatch(/Healthcare & Life Sciences is used by \d+ accounts?/);
      expect((await failure(businessLinesApi.deleteBusinessLine('bl-strategy')))?.message).toMatch(/Strategy & Growth is used by \d+ accounts? and \d+ deals?/);
    });

    it('count deals as a use of a service, even with no accounts', async () => {
      mockStore.businessLines = inactive(mockStore.businessLines, 'bl-operations');
      mockStore.accounts = mockStore.accounts.filter((a) => a.businessLineId !== 'bl-operations');
      expect((await failure(businessLinesApi.deleteBusinessLine('bl-operations')))?.message).toMatch(/Operational Transformation is used by \d+ deals?/);
    });

    it('never delete Financial / M&A, which the FA Pipeline depends on', async () => {
      mockStore.businessLines = inactive(mockStore.businessLines, 'bl-financial-ma');
      const error = await failure(businessLinesApi.deleteBusinessLine('bl-financial-ma'));
      expect(error?.status).toBe(409);
      expect(error?.message).toMatch(/FA Pipeline depends on it/);
    });

    it('delete once inactive and unused', async () => {
      mockStore.categories = [...mockStore.categories, { id: 'cat-new', name: 'Unused', status: 'INACTIVE' }];
      mockStore.subCategories = [...mockStore.subCategories, { id: 'sub-new', categoryId: 'cat-new', name: 'Unused sub', status: 'INACTIVE' }];
      mockStore.services = [...mockStore.services, { id: 'srv-new', name: 'Unused industry', status: 'INACTIVE' }];
      mockStore.businessLines = [{ ...mockStore.businessLines[0], id: 'bl-new', name: 'Unused service', status: 'INACTIVE', usesFaPipeline: false }, ...mockStore.businessLines];

      expect((await failure(categoriesApi.deleteCategory('cat-new')))?.message).toMatch(/1 sub-category/);
      await subCategoriesApi.deleteSubCategory('sub-new');
      await categoriesApi.deleteCategory('cat-new');
      await servicesApi.deleteService('srv-new');
      await businessLinesApi.deleteBusinessLine('bl-new');

      expect(mockStore.categories.some((c) => c.id === 'cat-new')).toBe(false);
      expect(mockStore.subCategories.some((s) => s.id === 'sub-new')).toBe(false);
      expect(mockStore.services.some((s) => s.id === 'srv-new')).toBe(false);
      expect(mockStore.businessLines.some((b) => b.id === 'bl-new')).toBe(false);
    });

    it('are refused for Members', async () => {
      signInAs('usr-1');
      expect((await failure(categoriesApi.deleteCategory('cat-investor')))?.status).toBe(403);
      expect((await failure(subCategoriesApi.deleteSubCategory('sub-listed')))?.status).toBe(403);
      expect((await failure(servicesApi.deleteService('srv-healthcare')))?.status).toBe(403);
      expect((await failure(businessLinesApi.deleteBusinessLine('bl-strategy')))?.status).toBe(403);
    });

    it.each([
      ['Categories', <CategoryListPage />, 'Delete category?', 'Delete Category', 'Deactivate category?'],
      ['Sub-categories', <SubCategoryListPage />, 'Delete sub-category?', 'Delete Sub-category', 'Deactivate sub-category?'],
      ['Industries', <ServiceListPage />, 'Delete industry?', 'Delete Industry', 'Deactivate industry?'],
      ['Services', <BusinessLineListPage />, 'Delete service?', 'Delete Service', 'Deactivate Service?'],
    ])('%s: Delete is off until the record is deactivated, then deletes it', async (_module, page, deleteTitle, deleteLabel, deactivateTitle) => {
      const user = userEvent.setup();
      const name = 'A Unused Record'; // Sorts first, so it's on page 1 of every list.
      mockStore.categories = [...mockStore.categories, { id: 'cat-new', name }];
      mockStore.subCategories = [...mockStore.subCategories, { id: 'sub-new', categoryId: 'cat-investor', name }];
      mockStore.services = [...mockStore.services, { id: 'srv-new', name }];
      mockStore.businessLines = [{ ...mockStore.businessLines[0], id: 'bl-new', name, usesFaPipeline: false }, ...mockStore.businessLines];
      renderPage(page);

      const del = await screen.findByRole('button', { name: `Delete ${name}` }, { timeout: 3000 });
      expect(del).toBeDisabled();
      expect(del).toHaveAttribute('title', 'Deactivate first to delete');

      await user.click(screen.getByRole('button', { name: `Deactivate ${name}` }));
      await confirm(deactivateTitle, 'Deactivate');

      await waitFor(() => expect(screen.getByRole('button', { name: `Delete ${name}` })).toBeEnabled(), { timeout: 3000 });
      await user.click(screen.getByRole('button', { name: `Delete ${name}` }));
      await confirm(deleteTitle, deleteLabel);

      await waitFor(() => expect(screen.queryByRole('button', { name: `Delete ${name}` })).not.toBeInTheDocument(), { timeout: 3000 });
    });

    it('show why on the page when an inactive record is still in use', async () => {
      const user = userEvent.setup();
      mockStore.categories = inactive(mockStore.categories, 'cat-investor');
      renderPage(<CategoryListPage />);

      await user.click(await screen.findByRole('button', { name: 'Delete Investor' }, { timeout: 3000 }));
      await confirm('Delete category?', 'Delete Category');

      expect(await screen.findByRole('alert')).toHaveTextContent(/Investor is used by/);
    });

    it('show why on the Services page too', async () => {
      const user = userEvent.setup();
      mockStore.businessLines = inactive(mockStore.businessLines, 'bl-strategy');
      renderPage(<BusinessLineListPage />);

      await user.click(await screen.findByRole('button', { name: 'Delete Strategy & Growth' }, { timeout: 3000 }));
      await confirm('Delete service?', 'Delete Service');

      expect(await screen.findByRole('alert')).toHaveTextContent(/Strategy & Growth is used by/);
    });
  });
});

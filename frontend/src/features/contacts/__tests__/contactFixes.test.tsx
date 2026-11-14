import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { handlers } from '../../../mocks/handlers';
import { mockStore } from '../../../mocks/store';
import { resetLookupStore } from '../../../mocks/handlers/lookupHelpers';
import { resetPipelineStore } from '../../../mocks/handlers/opportunities';
import { AuthProvider } from '../../../context/AuthContext';
import { apiClient, readBlobText } from '../../../api/client';
import { contactsApi } from '../../../api/contactsApi';
import { createMswAdapter } from '../../../test/mswAdapter';
import type { CurrentUser } from '../../../types/user';
import { ContactDetailPage } from '../pages/ContactDetailPage';
import { AccountPicker } from '../../accounts/components/AccountPicker';
import { validateContactImportRows } from '../../import-export/utils/rowValidator';
import { ImportLookupError, lookupContactImportReferences } from '../../import-export/utils/importLookups';
import { Modal } from '../../../components/common/Modal';
import { getResponse, http, HttpResponse } from 'msw';

const originalAdapter = apiClient.defaults.adapter;

const signInAs = (userId: string) => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const withProviders = (ui: React.ReactElement, path = '/') =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter initialEntries={[path]}>{ui}</MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

// More accounts than the old 100-row lists could hold; the target sorts last.
const addManyAccounts = (count: number) => {
  const template = mockStore.accounts[0];
  const extra = Array.from({ length: count }, (_, i) => ({
    ...template,
    id: `acc-bulk-${i}`,
    name: `Zeta Holdings ${String(i).padStart(3, '0')}`,
    country: 'Thailand',
  }));
  mockStore.accounts = [...mockStore.accounts, ...extra];
  return extra;
};

// More contacts than the old 1,000-row export could hold.
const addManyContacts = (count: number) => {
  const template = mockStore.contacts[0];
  const extra = Array.from({ length: count }, (_, i) => ({
    ...template,
    id: `con-bulk-${i}`,
    name: `Bulk Contact ${i}`,
    email: `bulk.contact.${i}@example.com`,
  }));
  mockStore.contacts = [...mockStore.contacts, ...extra];
};

describe('contact fixes', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(handlers);
    mockStore.reset();
    resetLookupStore();
    resetPipelineStore();
    signInAs('usr-ploy'); // ADMIN, manager of Danai (usr-1)
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
    sessionStorage.clear();
  });

  describe('export', () => {
    it('includes every matching contact, not just the first 1,000', async () => {
      addManyContacts(1100);
      const list = await contactsApi.getContacts({ page: 0, size: 10 });
      expect(list.totalElements).toBeGreaterThan(1000);

      const { blob, filename } = await contactsApi.exportContacts({}, 'csv');
      const lines = (await readBlobText(blob)).split('\r\n').filter((line) => line.trim());

      expect(filename).toMatch(/^contacts-\d{4}-\d{2}-\d{2}\.csv$/);
      expect(lines).toHaveLength(list.totalElements + 1); // header + every contact
    });

    it('applies the list filters, including the stage tab', async () => {
      const preliminary = await contactsApi.getContacts({ stage: 'PRELIMINARY', page: 0, size: 100 });
      const { blob } = await contactsApi.exportContacts({ stage: 'PRELIMINARY' }, 'csv');
      const lines = (await readBlobText(blob)).split('\r\n').filter((line) => line.trim());
      expect(lines).toHaveLength(preliminary.totalElements + 1);
    });
  });

  describe('Admin permissions on a team member’s contact', () => {
    it('shows Edit on the detail page for the owner’s manager', async () => {
      const teamContact = mockStore.contacts.find((c) => c.ownerId === 'usr-1' && !c.isClosed);
      expect(teamContact).toBeDefined();

      withProviders(
        <Routes>
          <Route path="/contacts/:id" element={<ContactDetailPage />} />
        </Routes>,
        `/contacts/${teamContact!.id}`
      );

      expect(await screen.findByTitle('Edit Contact')).toBeInTheDocument();
    });

    it('still shows Edit when the backend omits ownerManagerId (worked out from the Admin’s team)', async () => {
      // The real ContactResponse has no ownerManagerId yet; strip it the way the backend would.
      const withoutManager = http.get('*/api/contacts/:id', async ({ request }) => {
        const res = await getResponse(handlers, request);
        const body = await res!.json();
        delete body.ownerManagerId;
        return HttpResponse.json(body, { status: res!.status });
      });
      apiClient.defaults.adapter = createMswAdapter([withoutManager, ...handlers]);
      const teamContact = mockStore.contacts.find((c) => c.ownerId === 'usr-1' && !c.isClosed)!;

      withProviders(
        <Routes>
          <Route path="/contacts/:id" element={<ContactDetailPage />} />
        </Routes>,
        `/contacts/${teamContact.id}`
      );

      expect(await screen.findByTitle('Edit Contact')).toBeInTheDocument();
    });
  });

  describe('account picker', () => {
    it('finds accounts beyond the first 100 by searching the server', async () => {
      addManyAccounts(150);
      const onChange = vi.fn();
      const user = userEvent.setup();
      withProviders(<AccountPicker value="" onChange={onChange} />);

      await user.click(screen.getByRole('combobox'));
      await user.type(screen.getByRole('combobox'), 'Zeta Holdings 149');
      await user.click(await screen.findByRole('option', { name: /Zeta Holdings 149/ }));

      expect(onChange).toHaveBeenCalledWith(expect.objectContaining({ id: 'acc-bulk-149', name: 'Zeta Holdings 149' }));
    });

    it('inside a dialog: does not open on autofocus, and Escape closes only the list', async () => {
      const onClose = vi.fn();
      const user = userEvent.setup();
      withProviders(
        <Modal open title="Upload" onClose={onClose}>
          <AccountPicker value="" onChange={() => {}} />
        </Modal>
      );

      const input = screen.getByRole('combobox');
      expect(input).toHaveFocus(); // the dialog focused it
      expect(screen.queryByRole('listbox')).not.toBeInTheDocument();

      await user.click(input);
      expect(screen.getByRole('listbox')).toBeInTheDocument();
      await user.keyboard('{Escape}');

      expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
      expect(onClose).not.toHaveBeenCalled();
    });

    it('closes the list when focus moves to another field', async () => {
      const user = userEvent.setup();
      withProviders(
        <>
          <AccountPicker value="" onChange={() => {}} />
          <input aria-label="Next field" />
        </>
      );

      await user.click(screen.getByRole('combobox'));
      expect(screen.getByRole('listbox')).toBeInTheDocument();
      await user.tab();

      expect(screen.getByLabelText('Next field')).toHaveFocus();
      expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
    });
  });

  describe('contact import', () => {
    const headers = ['Name*', 'Company*', 'Tier*', 'Owner username'];
    const admin = { id: 'usr-ploy', role: 'ADMIN', username: 'ploy.s', name: 'Ploy S.' } as CurrentUser;

    it('accepts a company that is not among the first 100 accounts', async () => {
      addManyAccounts(150);
      const rows = [{ 'Name*': 'Nok Import', 'Company*': 'Zeta Holdings 149', 'Tier*': '1', 'Owner username': '' }];

      const refs = await lookupContactImportReferences(headers, rows);
      const result = await validateContactImportRows(headers, rows, refs.accounts, [], admin, refs.existingContacts);

      expect(refs.accounts.map((a) => a.id)).toContain('acc-bulk-149');
      expect(result.rows[0].errors).toEqual([]);
      expect(result.rows[0].data.companyId).toBe('acc-bulk-149');
    });

    it('matches the owner by display name or code, since /users/options has no username', async () => {
      const users = [{ id: 'usr-1', name: 'Danai K.', code: 'DK' }];
      const accounts = [{ id: 'acc-1', name: 'Acme Example' }];
      for (const owner of ['Danai K.', 'dk']) {
        const rows = [{ 'Name*': 'Owner Match', 'Company*': 'Acme Example', 'Tier*': '2', 'Owner username': owner }];
        const result = await validateContactImportRows(headers, rows, accounts, users, admin, []);
        expect(result.rows[0].errors).toEqual([]);
        expect(result.rows[0].data.ownerId).toBe('usr-1');
      }
    });

    it('flags a row as a duplicate of an existing contact found on the server', async () => {
      const existing = mockStore.contacts.find((c) => c.email);
      const company = mockStore.accounts.find((a) => a.id === existing!.companyId)!;
      const rows = [{ 'Name*': 'Someone New', 'Company*': company.name, 'Tier*': '1', Email: existing!.email!, 'Owner username': '' }];
      const withEmail = [...headers, 'Email'];

      const refs = await lookupContactImportReferences(withEmail, rows);
      const result = await validateContactImportRows(withEmail, rows, refs.accounts, [], admin, refs.existingContacts);

      expect(result.rows[0].duplicateReason).toMatch(/already exists in CRM/);
    });

    it('finds an exact company name hidden behind many partial matches', async () => {
      // 60 accounts contain "Zeta" and sort before it, so a first page of 20 would miss "Zeta".
      const template = mockStore.accounts[0];
      mockStore.accounts = [
        ...mockStore.accounts,
        ...Array.from({ length: 60 }, (_, i) => ({ ...template, id: `acc-alpha-${i}`, name: `Alpha Zeta ${i}` })),
        { ...template, id: 'acc-zeta', name: 'Zeta' },
      ];
      const rows = [{ 'Name*': 'Exact Match', 'Company*': 'zeta', 'Tier*': '1', 'Owner username': '' }];

      const refs = await lookupContactImportReferences(headers, rows);
      const result = await validateContactImportRows(headers, rows, refs.accounts, [], admin, refs.existingContacts);

      expect(result.rows[0].data.companyId).toBe('acc-zeta');
      expect(result.rows[0].errors).toEqual([]);
    });

    it('flags a same-name, same-company duplicate even when the row has a new email', async () => {
      const existing = mockStore.contacts.find((c) => c.companyId)!;
      const company = mockStore.accounts.find((a) => a.id === existing.companyId)!;
      const withEmail = [...headers, 'Email'];
      const rows = [{ 'Name*': existing.name, 'Company*': company.name, 'Tier*': '1', Email: 'brand.new@example.com', 'Owner username': '' }];

      const refs = await lookupContactImportReferences(withEmail, rows);
      const result = await validateContactImportRows(withEmail, rows, refs.accounts, [], admin, refs.existingContacts);

      expect(result.rows[0].duplicateReason).toBeTruthy();
    });

    it('fails with a clear message instead of marking rows "Unknown company" when lookups fail', async () => {
      const msw = createMswAdapter(handlers);
      apiClient.defaults.adapter = async (config) => {
        if (String(config.url).includes('/accounts')) throw new Error('Network Error');
        return msw(config);
      };
      const rows = [{ 'Name*': 'Any', 'Company*': 'Siam Care', 'Tier*': '1', 'Owner username': '' }];

      await expect(lookupContactImportReferences(headers, rows)).rejects.toBeInstanceOf(ImportLookupError);
    });
  });
});

describe('api client', () => {
  it('reads the error message from a Blob error body (file downloads)', async () => {
    const original = apiClient.defaults.adapter;
    apiClient.defaults.adapter = async (config) => {
      const data = new Blob([JSON.stringify({ status: 400, message: 'Export limit exceeded.' })], { type: 'application/json' });
      throw Object.assign(new Error('Request failed with status code 400'), {
        isAxiosError: true,
        config,
        response: { data, status: 400, statusText: '400', headers: {}, config },
        toJSON: () => ({}),
      });
    };
    try {
      await expect(apiClient.get('/contacts/export', { responseType: 'blob' })).rejects.toThrow('Export limit exceeded.');
    } finally {
      apiClient.defaults.adapter = original;
    }
  });
});

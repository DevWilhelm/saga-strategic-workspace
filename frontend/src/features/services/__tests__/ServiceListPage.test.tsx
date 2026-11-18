import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ServiceListPage } from '../pages/ServiceListPage';
import { serviceHandlers } from '../../../mocks/handlers/services';
import { resetLookupStore } from '../../../mocks/handlers/lookupHelpers';
import { mockStore } from '../../../mocks/store';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';

const originalAdapter = apiClient.defaults.adapter;

// The mock store answers as this user (see MockStore.getCurrentMockUserId).
const actAs = (userId: 'usr-ploy' | 'usr-1') => sessionStorage.setItem('dev_mock_user_id', userId);

const renderPage = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <ServiceListPage />
    </QueryClientProvider>
  );

describe('ServiceListPage', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(serviceHandlers);
    resetLookupStore();
    actAs('usr-ploy'); // ADMIN
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  it('lists the services from the mock store by name', async () => {
    renderPage();

    expect(await screen.findByText('Automotive & Mobility')).toBeInTheDocument();
    expect(screen.getByText('Showing 1–10 of 10')).toBeInTheDocument();
    const [, firstRow] = screen.getAllByRole('row');
    expect(firstRow).toHaveTextContent('Automotive & Mobility');
    expect(firstRow).toHaveTextContent('Active');
  });

  it('searches by name', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByText('Automotive & Mobility');

    await user.type(screen.getByLabelText('Search industries'), 'energy');

    await waitFor(() => expect(screen.queryByText('Automotive & Mobility')).not.toBeInTheDocument());
    expect(screen.getByText('Energy & Renewables')).toBeInTheDocument();
  });

  it('checks the form, reports a duplicate, then adds a service the Accounts form can use', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByText('Automotive & Mobility');

    await user.click(screen.getByRole('button', { name: 'Add industry' }));
    const dialog = screen.getByRole('dialog', { name: 'Add industry' });
    const submit = within(dialog).getByRole('button', { name: 'Add industry' });

    await user.click(submit);
    expect(within(dialog).getByText('Enter an industry name.')).toBeInTheDocument();

    const name = within(dialog).getByLabelText(/Name/);
    await user.type(name, 'consumer & retail');
    await user.click(submit);
    expect(
      await within(dialog).findByText("An industry named 'consumer & retail' already exists.")
    ).toBeInTheDocument();

    await user.clear(name);
    await user.type(name, 'Valuation Advisory');
    await user.click(submit);

    expect(await screen.findByRole('status')).toHaveTextContent('Valuation Advisory was added.');
    // Same store as GET /api/accounts/lookups, so the account form's Service dropdown has it.
    expect(mockStore.services.map((s) => s.name)).toContain('Valuation Advisory');
  });

  it('deactivates a service after confirmation', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByText('Consumer & Retail');

    await user.click(screen.getByRole('button', { name: 'Deactivate Consumer & Retail' }));
    const dialog = screen.getByRole('dialog', { name: 'Deactivate industry?' });
    await user.click(within(dialog).getByRole('button', { name: 'Deactivate' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Consumer & Retail is now inactive.');
    const row = await screen.findByRole('row', { name: /Consumer & Retail/ });
    await waitFor(() => expect(within(row).getByText('Inactive')).toBeInTheDocument());
  });

  it('shows the server message when a member tries to save', async () => {
    actAs('usr-1'); // MEMBER: no lookup.manage
    const user = userEvent.setup();
    renderPage();
    await screen.findByText('Automotive & Mobility');

    await user.click(screen.getByRole('button', { name: 'Edit Automotive & Mobility' }));
    const dialog = screen.getByRole('dialog', { name: 'Edit industry' });
    await user.click(within(dialog).getByRole('button', { name: 'Save changes' }));

    expect(await within(dialog).findByRole('alert')).toHaveTextContent(
      'You do not have permission to manage industries.'
    );
  });
});

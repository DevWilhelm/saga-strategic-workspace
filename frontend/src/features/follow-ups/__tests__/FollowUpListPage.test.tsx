import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { FollowUpListPage } from '../pages/FollowUpListPage';
import { followUpHandlers, resetFollowUpStore } from '../../../mocks/handlers/followUps';
import { contactHandlers } from '../../../mocks/handlers/contacts';
import { userHandlers } from '../../../mocks/handlers/users';
import { mockStore, INITIAL_FOLLOW_UPS } from '../../../mocks/store';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';
import { addDaysISO, todayISO } from '../../../utils/dates';

const originalAdapter = apiClient.defaults.adapter;

// Signed in as this mock user (token present, mock store answers as them).
const signInAs = (userId: 'usr-ploy' | 'usr-1') => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const renderPage = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter>
          <FollowUpListPage />
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

const tab = (label: RegExp) => screen.getByRole('button', { name: label });

// Expectations come from Bside's seed data, so they follow it if it changes.
const today = todayISO();
const open = INITIAL_FOLLOW_UPS.filter((f) => !f.isDone);
const overdue = open.filter((f) => f.dueDate < today);
const done = INITIAL_FOLLOW_UPS.filter((f) => f.isDone);
const ployOpen = open.filter((f) => f.ownerId === 'usr-ploy').sort((a, b) => a.dueDate.localeCompare(b.dueDate));

describe('FollowUpListPage', () => {
  beforeEach(() => {
    // Our read-only list endpoints plus Bside's follow-up write endpoints.
    apiClient.defaults.adapter = createMswAdapter([...followUpHandlers, ...contactHandlers, ...userHandlers]);
    resetFollowUpStore();
    signInAs('usr-ploy'); // ADMIN, manager of Danai, Michael, Elena and David
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  it('shows my open follow-ups by default, soonest first', async () => {
    renderPage();

    expect(await screen.findByText(ployOpen[0].action)).toBeInTheDocument();
    const [, firstRow] = screen.getAllByRole('row');
    expect(firstRow).toHaveTextContent(ployOpen[0].action);
    await waitFor(() => expect(tab(/^All open/)).toHaveTextContent(String(ployOpen.length)));
  });

  it("counts everyone's follow-ups by tab, with completed ones under Done", async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByText(ployOpen[0].action);
    await user.selectOptions(screen.getByLabelText('Whose follow-ups'), 'everyone');

    await waitFor(() => expect(tab(/^Overdue/)).toHaveTextContent(String(overdue.length)));
    expect(tab(/^Done/)).toHaveTextContent(String(done.length));

    await user.click(tab(/^Done/));
    expect(await screen.findByText(done[0].action)).toBeInTheDocument();
    expect(screen.getAllByText(/^Result:/).length).toBeGreaterThan(0);
  });

  it("marks a follow-up done with Bside's dialog and schedules the next one", async () => {
    const user = userEvent.setup();
    const target = overdue.find((f) => f.ownerId === 'usr-ploy')!;
    renderPage();

    await user.click(await screen.findByRole('button', { name: `Mark done: ${target.action}` }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByPlaceholderText(/What was the outcome/), 'Term sheet agreed in principle.');
    await user.click(within(dialog).getByRole('button', { name: /Mark as Done/ }));

    expect(await screen.findByRole('status')).toHaveTextContent(`Done: ${target.action}.`);
    expect(mockStore.followUps.find((f) => f.id === target.id)).toMatchObject({
      isDone: true,
      doneDate: today,
      resultNote: 'Term sheet agreed in principle.',
    });
    // The dialog schedules the next follow-up for the same contact by default.
    expect(
      mockStore.followUps.some((f) => f.contactId === target.contactId && !f.isDone && f.id !== target.id)
    ).toBe(true);
    await waitFor(() => expect(tab(/^Overdue/)).toHaveTextContent(String(overdue.filter((f) => f.ownerId === 'usr-ploy').length - 1)));
  });

  it('adds a follow-up through the contact endpoint, only for contacts I can manage', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByText(ployOpen[0].action);

    await user.click(screen.getByRole('button', { name: 'Add follow-up' }));
    const dialog = screen.getByRole('dialog', { name: 'Add follow-up' });
    const contact = within(dialog).getByLabelText(/^Contact/);
    await within(contact).findByRole('option', { name: /Thanawat Ratanaporn/ });
    // Nathalie Dupont belongs to the Super Admin, outside Ploy's team.
    expect(within(contact).queryByRole('option', { name: /Nathalie Dupont/ })).not.toBeInTheDocument();

    await user.selectOptions(contact, 'cnt-003');
    await user.type(within(dialog).getByLabelText(/Next action/), 'Book hospital walkthrough');
    await user.type(within(dialog).getByLabelText(/Repeat every/), '14');
    await user.click(within(dialog).getByRole('button', { name: 'Add follow-up' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Follow-up with Thanawat Ratanaporn added');
    expect(mockStore.followUps.find((f) => f.action === 'Book hospital walkthrough')).toMatchObject({
      contactId: 'cnt-003',
      ownerId: 'usr-ploy',
      period: 14,
      isDone: false,
      dueDate: addDaysISO(today, 7),
    });
  });

  it("keeps follow-ups on contacts outside my team view only", async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByText(ployOpen[0].action);
    await user.selectOptions(screen.getByLabelText('Whose follow-ups'), 'everyone');
    await user.type(screen.getByLabelText('Search follow-ups'), 'Nathalie');

    // The filtered list can take over a second on a busy machine.
    const row = await screen.findByRole('row', { name: /Nathalie Dupont/ }, { timeout: 3000 });
    expect(within(row).getByText('View only')).toBeInTheDocument();
  });

  it('deletes a follow-up after user confirmation', async () => {
    const user = userEvent.setup();
    const target = ployOpen[0];
    renderPage();
    await screen.findByText(target.action);

    await user.click(screen.getByRole('button', { name: `Delete ${target.action}` }));
    const dialog = screen.getByRole('dialog', { name: 'Delete Follow-up' });
    expect(within(dialog).getByText(/Are you sure you want to delete/)).toBeInTheDocument();

    await user.click(within(dialog).getByRole('button', { name: 'Delete' }));

    expect(await screen.findByRole('status')).toHaveTextContent(`Follow-up "${target.action}" deleted.`);
    expect(mockStore.followUps.find((f) => f.id === target.id)).toBeUndefined();
  });
});

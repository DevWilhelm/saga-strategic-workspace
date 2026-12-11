import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { apiClient } from '../../../api/client';
import { workApi } from '../../../api/workApi';
import { createMswAdapter } from '../../../test/mswAdapter';
import { authHandlers } from '../../../mocks/handlers/auth';
import { userHandlers } from '../../../mocks/handlers/users';
import { leaveHandlers } from '../../../mocks/handlers/leave';
import { resetWorkStore, workHandlers } from '../../../mocks/handlers/work';
import { Sidebar } from '../../../components/layout/Sidebar';
import { MyDayPage } from '../pages/MyDayPage';
import { DailyCallPage } from '../pages/DailyCallPage';
import { TasksPage } from '../pages/TasksPage';
import { WorkSettingsPage } from '../pages/WorkSettingsPage';

// Work Plan (SPEC.md, section 12). Mock users: usr-1 Danai (Member), usr-2 Michael (Member), usr-ploy Ploy (Admin),
// usr-super Alex (Super Admin), usr-5 Pim (leave-only). Sample work: Danai planned three lines on the previous working
// day and has one overdue task; Ploy has already written today's update.
const originalAdapter = apiClient.defaults.adapter;

const signInAs = (userId: string) => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const renderPage = (page: React.ReactNode, withSidebar = false) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter initialEntries={['/work']}>
          {withSidebar && <Sidebar isOpen onClose={() => {}} />}
          {page}
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

describe('Work Plan', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter([...authHandlers, ...userHandlers, ...leaveHandlers, ...workHandlers]);
    resetWorkStore();
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
    sessionStorage.clear();
  });

  it('My Day: ticks a planned line as done, carries the rest over and saves by itself', async () => {
    signInAs('usr-1');
    const user = userEvent.setup();
    renderPage(<MyDayPage />);
    expect(await screen.findByText("You haven't written today's update yet.")).toBeInTheDocument();
    const plan = screen.getByRole('region', { name: 'Your previous plan' });
    await user.click(within(plan).getByRole('checkbox', { name: 'Done: Read the market report' }));
    expect(screen.getByRole('textbox', { name: 'Done line 1' })).toHaveValue('Read the market report');
    await user.click(within(plan).getByRole('button', { name: 'Carry over the rest (2)' }));
    expect(screen.getByRole('textbox', { name: 'Today & next line 2' })).toHaveValue('Update the BD pipeline list');

    // "BD:" is recognised as the Business development project when the field is left.
    await user.type(screen.getByRole('textbox', { name: 'Today & next line 2' }), '{Enter}BD: call the trade fair leads');
    await user.click(screen.getByLabelText(/Blockers/));
    expect(screen.getByRole('textbox', { name: 'Today & next line 3' })).toHaveValue('call the trade fair leads');
    expect(screen.getByRole('combobox', { name: 'Today & next line 3 project' })).toHaveDisplayValue('BD');

    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('Saved'), { timeout: 4000 });
    const saved = await workApi.myDay();
    expect(saved.update?.done.map((l) => l.text)).toEqual(['Read the market report']);
    expect(saved.update?.next.map((l) => l.text)).toEqual([
      'Draft the store operations slides',
      'Update the BD pipeline list',
      'call the trade fair leads',
    ]);
    expect(saved.update?.next[2].project?.code).toBe('BD');
  });

  it('My Day: an edit made just before switching day is still saved', async () => {
    signInAs('usr-1');
    const user = userEvent.setup();
    renderPage(<MyDayPage />);
    await screen.findByText("You haven't written today's update yet.");
    await user.type(screen.getByRole('textbox', { name: 'Done line 1' }), 'Quick note');
    await user.click(screen.getByRole('button', { name: 'Next day' }));   // before the save timer fires
    await waitFor(async () => expect((await workApi.myDay()).update?.done.map((l) => l.text)).toEqual(['Quick note']));
  });

  it("Daily Call: shows who has updated, their lines and blockers, in the Super Admin's order", async () => {
    signInAs('usr-super');
    const user = userEvent.setup();
    const { unmount } = renderPage(<WorkSettingsPage />);
    const row = (await screen.findByText('Michael Chang')).closest('li')!;
    await user.click(within(row).getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Move Ploy S. up' }));
    await user.click(screen.getByRole('button', { name: 'Save order' }));
    expect(await screen.findByText('Call order saved.')).toBeInTheDocument();
    unmount();

    signInAs('usr-2');
    renderPage(<DailyCallPage />);
    const cards = await screen.findAllByRole('heading', { level: 2 });
    expect(cards.map((h) => h.textContent)).not.toContain('Michael Chang');
    const ploy = screen.getByRole('heading', { level: 2, name: 'Ploy S.' }).closest('li')!;
    expect(within(ploy).getByText('Updated')).toBeInTheDocument();
    expect(within(ploy).getByText('Prepared the call agenda')).toBeInTheDocument();
    const danai = screen.getByRole('heading', { level: 2, name: 'Danai K.' }).closest('li')!;
    expect(within(danai).getByText('Not updated yet')).toBeInTheDocument();

    // The previous working day has Michael's blocker in the week grid.
    await user.click(screen.getByRole('tab', { name: 'Week grid' }));
    expect(await screen.findByRole('table', { name: 'Week grid' })).toBeInTheDocument();
  });

  it('Tasks: my list shows overdue work, the menu shows the overdue badge, and others see a read-only task', async () => {
    signInAs('usr-1');
    const user = userEvent.setup();
    renderPage(<TasksPage />, true);
    expect(await screen.findByText('Update the BD pipeline list')).toBeInTheDocument();
    expect(screen.getByText('Draft the store operations slides')).toBeInTheDocument();
    expect(screen.queryByText('Supplier shortlist')).not.toBeInTheDocument();
    expect(await screen.findByLabelText('1 overdue')).toBeInTheDocument();
    const nav = screen.getByRole('navigation', { name: 'Main Navigation' });
    expect(within(nav).getByText('Work Plan')).toBeInTheDocument();
    expect(within(nav).queryByText('Work Plan Settings')).not.toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'All tasks' }));
    await user.click(await screen.findByText('Supplier shortlist'));
    expect(await screen.findByText('Only the people on this task, its creator and Admins can change it.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Save' })).not.toBeInTheDocument();
    await user.click(screen.getAllByRole('button', { name: 'Close' }).at(-1)!);

    // A new task, given to Michael.
    await user.click(screen.getByRole('button', { name: 'New task' }));
    const dialog = await screen.findByRole('dialog', { name: 'New task' });
    await user.type(within(dialog).getByLabelText(/^Title/), 'Book the venue');
    await user.selectOptions(within(dialog).getByLabelText(/^Assignee/), 'Michael Chang');
    await user.click(screen.getByRole('button', { name: 'Create task' }));
    expect(await screen.findByText('Book the venue')).toBeInTheDocument();

    // Board view: one column per status.
    await user.click(screen.getByRole('tab', { name: 'Board' }));
    const board = await screen.findByLabelText('Task board');
    expect(within(board).getByRole('region', { name: 'Blocked' })).toHaveTextContent('Label review with the client');
  });

  it('leave-only users get the Work Plan menu and My Day', async () => {
    signInAs('usr-5');
    renderPage(<MyDayPage />, true);
    expect(await screen.findByRole('heading', { name: 'My Day' })).toBeInTheDocument();
    const nav = screen.getByRole('navigation', { name: 'Main Navigation' });
    expect(within(nav).getByText('Daily Call')).toBeInTheDocument();
    // CRM items go once /api/me says the user is leave-only.
    await waitFor(() => expect(within(nav).queryByText('Accounts')).not.toBeInTheDocument());
  });
});

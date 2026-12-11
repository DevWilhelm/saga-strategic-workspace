import { afterAll, afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

// "Today" is Wednesday 3 March 2027, set before any module reads the date (the pages and the
// mock compute "this year" when they load). Only Date is faked; timers stay real.
vi.hoisted(() => {
  vi.useFakeTimers({ toFake: ['Date'] });
  vi.setSystemTime(new Date('2027-03-03T09:00:00'));
});

import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { apiClient } from '../../../api/client';
import { leaveApi } from '../../../api/leaveApi';
import { createMswAdapter } from '../../../test/mswAdapter';
import { leaveHandlers, resetLeaveStore } from '../../../mocks/handlers/leave';
import { userHandlers } from '../../../mocks/handlers/users';
import { MyLeavePage } from '../pages/MyLeavePage';
import { LeaveApprovalsPage } from '../pages/LeaveApprovalsPage';

const originalAdapter = apiClient.defaults.adapter;

// usr-ploy is an Admin who manages usr-1 … usr-4 (Members). Mock users default to employees
// who joined in Jan 2025, so they have their full Personal and Annual Leave.
// Two-step approval (SPEC.md, section 9): in mock mode Ploy approves first and Alex (usr-super) gives the final approval.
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

const openApplyDialog = async (user: ReturnType<typeof userEvent.setup>) => {
  await user.click(await screen.findByRole('button', { name: /apply for leave/i }));
  return screen.findByRole('dialog', { name: 'Apply for leave' });
};

const setDate = async (user: ReturnType<typeof userEvent.setup>, label: string, iso: string) => {
  const input = screen.getByLabelText(new RegExp(`^${label}`));
  await user.clear(input);
  await user.type(input, iso);
};

describe('Leave', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter([...leaveHandlers, ...userHandlers]);
    resetLeaveStore();
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });
  afterAll(() => {
    vi.useRealTimers();
  });

  it('shows the balance, applies for Personal Leave, and cancels it', async () => {
    signInAs('usr-1');
    const user = userEvent.setup();
    renderPage(<MyLeavePage />);

    expect(await screen.findByText('Personal Leave', { selector: 'div' })).toBeInTheDocument();
    expect(await screen.findByText('0 days taken · 0 days waiting · 3 days a year')).toBeInTheDocument();

    const dialog = await openApplyDialog(user);
    await setDate(user, 'First day', '2027-03-15');
    await setDate(user, 'Last day', '2027-03-16');
    await user.type(within(dialog).getByLabelText(/^Reason/), 'Family matter');
    // The preview shows what the request uses before it is sent.
    expect(await within(dialog).findByText('2 days')).toBeInTheDocument();
    expect(within(dialog).getByText(/1 day left after this/)).toBeInTheDocument();

    await user.click(within(dialog).getByRole('button', { name: 'Send for approval' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Personal Leave, 2 days sent to Ploy S. for approval.');
    const row = (await screen.findByText('15 Mar 2027 – 16 Mar 2027')).closest('tr')!;
    expect(within(row).getByText('Waiting for first approval')).toBeInTheDocument();
    expect(within(row).getByText('Waiting for Ploy S.')).toBeInTheDocument();

    await user.click(within(row).getByRole('button', { name: /cancel leave/i }));
    await user.click(await screen.findByRole('button', { name: 'Cancel leave' }));
    await waitFor(() => expect(within(row).getByText('Cancelled')).toBeInTheDocument());
  });

  it('needs a reason for Personal Leave and skips public holidays', async () => {
    signInAs('usr-1');
    const user = userEvent.setup();
    renderPage(<MyLeavePage />);

    const dialog = await openApplyDialog(user);
    // Mon 12 – Fri 16 April 2027, with Songkran on 13–15 April.
    await setDate(user, 'First day', '2027-04-12');
    await setDate(user, 'Last day', '2027-04-16');
    expect(await within(dialog).findByText(/not counting Songkran/)).toBeInTheDocument();
    expect(within(dialog).getByText('2 days')).toBeInTheDocument();

    await user.click(within(dialog).getByRole('button', { name: 'Send for approval' }));
    expect(await within(dialog).findByText('Please give a reason for Personal Leave.')).toBeInTheDocument();
  });

  it('records Sick Leave straight away, without approval', async () => {
    signInAs('usr-2');
    const user = userEvent.setup();
    renderPage(<MyLeavePage />);

    const dialog = await openApplyDialog(user);
    await user.selectOptions(within(dialog).getByLabelText(/^Type of leave/), 'SICK');
    await setDate(user, 'First day', '2027-03-01');
    await setDate(user, 'Last day', '2027-03-02');
    await user.click(within(dialog).getByRole('button', { name: 'Record sick leave' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Sick Leave, 2 days recorded.');
    const row = (await screen.findByText('1 Mar 2027 – 2 Mar 2027')).closest('tr')!;
    expect(within(row).getByText('Recorded')).toBeInTheDocument();
  });

  it('needs a first and a final approval, after which the applicant can no longer cancel', async () => {
    signInAs('usr-1');
    const leave = await leaveApi.apply({
      leaveType: 'PERSONAL',
      startDate: '2027-03-15',
      endDate: '2027-03-15',
      partOfDay: 'FULL',
      reason: 'Moving house',
    });

    // Step 1: Ploy, the first approver.
    signInAs('usr-ploy');
    const user = userEvent.setup();
    const first = renderPage(<LeaveApprovalsPage />);
    expect(await screen.findByRole('tab', { name: /Waiting for you \(1\)/ })).toBeInTheDocument();
    const row = (await screen.findByText('Moving house')).closest('tr')!;
    await user.click(within(row).getByRole('button', { name: /^Approve/ }));
    const approve = await screen.findByRole('dialog', { name: 'Approve leave' });
    await user.type(within(approve).getByLabelText(/^Comment/), 'Fine by me');
    await user.click(within(approve).getByRole('button', { name: 'Approve' }));
    expect(await screen.findByRole('status')).toHaveTextContent(
      /^First approval given: .+'s Personal Leave now goes to Alex Mercer for final approval\.$/
    );
    first.unmount();

    // The applicant can still cancel while it waits for the final approval.
    signInAs('usr-1');
    expect((await leaveApi.getRequests('mine')).find((r) => r.id === leave.id)).toMatchObject({
      status: 'PENDING_FINAL',
      canCancel: true,
    });

    // Step 2: Alex, the final approver, sees Ploy's comment.
    signInAs('usr-super');
    renderPage(<LeaveApprovalsPage />);
    const finalRow = (await screen.findByText('Moving house')).closest('tr')!;
    expect(within(finalRow).getByText(/First approval: Ploy S\./)).toBeInTheDocument();
    await user.click(within(finalRow).getByRole('button', { name: /^Approve/ }));
    const finalDialog = await screen.findByRole('dialog', { name: 'Approve leave' });
    await user.click(within(finalDialog).getByRole('button', { name: 'Give final approval' }));
    expect(await screen.findByRole('status')).toHaveTextContent(/^Final approval given: .+'s Personal Leave is approved\.$/);

    // Locked for the applicant now.
    signInAs('usr-1');
    const after = (await leaveApi.getRequests('mine')).find((r) => r.id === leave.id)!;
    expect(after).toMatchObject({ status: 'APPROVED', canCancel: false });
    await expect(leaveApi.cancel(leave.id)).rejects.toThrow(/final approval, so it can't be cancelled/);
  });

  it('lets the first approver reject with a reason, and hides approvals from everyone else', async () => {
    signInAs('usr-2');
    await leaveApi.apply({ leaveType: 'ANNUAL', startDate: '2027-03-22', endDate: '2027-03-23', partOfDay: 'FULL' });

    signInAs('usr-ploy');
    const user = userEvent.setup();
    const view = renderPage(<LeaveApprovalsPage />);
    expect(await screen.findByRole('tab', { name: /Waiting for you \(1\)/ })).toBeInTheDocument();
    const row = (await screen.findByText('22 Mar 2027 – 23 Mar 2027')).closest('tr')!;
    await user.click(await within(row).findByRole('button', { name: /^Reject/ }));
    const reject = await screen.findByRole('dialog', { name: 'Reject leave' });
    await user.click(within(reject).getByRole('button', { name: 'Reject' }));
    expect(await within(reject).findByText('Please give a reason for rejecting.')).toBeInTheDocument();
    await user.type(within(reject).getByLabelText(/^Reason for rejecting/), 'Quarter-end close');
    await user.click(within(reject).getByRole('button', { name: 'Reject' }));
    expect(await screen.findByText('Nothing is waiting for you.')).toBeInTheDocument();
    view.unmount();

    // A Member who isn't an approver sees an explanation, not a list.
    signInAs('usr-3');
    renderPage(<LeaveApprovalsPage />);
    expect(await screen.findByText(/You aren't one of the two leave approvers/)).toBeInTheDocument();
  });
});

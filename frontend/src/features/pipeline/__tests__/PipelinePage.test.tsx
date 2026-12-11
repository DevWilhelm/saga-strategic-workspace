import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { PipelinePage } from '../pages/PipelinePage';
import { opportunityHandlers, resetPipelineStore } from '../../../mocks/handlers/opportunities';
import { followUpHandlers } from '../../../mocks/handlers/followUps';
import { serviceHandlers } from '../../../mocks/handlers/services';
import { businessLineHandlers } from '../../../mocks/handlers/businessLines';
import { userHandlers } from '../../../mocks/handlers/users';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';

const originalAdapter = apiClient.defaults.adapter;

const signInAs = (userId: 'usr-ploy' | 'usr-1') => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const renderPage = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter>
          <PipelinePage />
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

const column = (stage: RegExp) => screen.getByRole('region', { name: stage });

// The first board render can take over a second when the whole suite runs at once.
const findFirstCard = (name: string) => screen.findByRole('article', { name }, { timeout: 3000 });

describe('PipelinePage', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter([
      ...opportunityHandlers,
      ...followUpHandlers,
      ...serviceHandlers,
      ...businessLineHandlers,
      ...userHandlers,
    ]);
    resetPipelineStore();
    signInAs('usr-ploy'); // ADMIN, manager of Danai, Michael, Elena and David
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  it('shows the summary and every deal in its stage column', async () => {
    renderPage();

    expect(await findFirstCard('Siam Care – Strategy & Growth')).toBeInTheDocument();
    // The whole team's deals replace "My deals" once the Admin role has loaded.
    expect(await screen.findByRole('region', { name: /^Qualified: 3 deals/ }, { timeout: 3000 })).toBeInTheDocument();
    expect(column(/^Proposal: 2 deals/)).toBeInTheDocument();
    expect(column(/^Negotiation: 2 deals/)).toBeInTheDocument();
    expect(column(/^Won: 2 deals/)).toBeInTheDocument();
    // Closed deals of any date show (SPEC.md, section 13): one was lost 150 days ago.
    expect(column(/^Lost: 2 deals/)).toBeInTheDocument();

    const winRate = (await screen.findByText('Win rate · all time', {}, { timeout: 3000 })).parentElement!.parentElement!;
    await waitFor(() => expect(winRate).toHaveTextContent('50%'));
    expect(winRate).toHaveTextContent('2 won ($170K) · 2 lost');
    expect(screen.getByText('Weighted forecast')).toBeInTheDocument();
  });

  it('moves a deal between open stages from its menu', async () => {
    const user = userEvent.setup();
    renderPage();
    const card = await findFirstCard('Victoria Harbour Capital – Operational Transformation');

    await user.selectOptions(within(card).getByLabelText(/Move .* to stage/), 'PROPOSAL');

    expect(await screen.findByText('Victoria Harbour Capital – Operational Transformation moved to Proposal.')).toBeInTheDocument();
    expect(
      await within(column(/^Proposal: 3 deals/)).findByRole('article', { name: 'Victoria Harbour Capital – Operational Transformation' })
    ).toBeInTheDocument();
  });

  it('asks for the final value before marking a deal won', async () => {
    const user = userEvent.setup();
    renderPage();
    const card = await findFirstCard('Victoria Harbour Capital – Strategy & Growth');

    await user.selectOptions(within(card).getByLabelText(/Move .* to stage/), 'WON');
    const dialog = await screen.findByRole('dialog', { name: 'Mark deal as won' });
    expect(within(dialog).getByLabelText(/Final value \(USD\)/)).toHaveValue(85000);
    await user.click(within(dialog).getByRole('button', { name: 'Mark won' }));

    expect(await screen.findByText('Victoria Harbour Capital – Strategy & Growth won: $85,000.')).toBeInTheDocument();
    expect(
      await within(column(/^Won: 3 deals/)).findByRole('article', { name: 'Victoria Harbour Capital – Strategy & Growth' })
    ).toBeInTheDocument();
  });

  it('starts Members on their own deals and shows others as view only', async () => {
    const user = userEvent.setup();
    signInAs('usr-1');
    renderPage();

    expect(await findFirstCard('Hangang Biopharma – Customized Services')).toBeInTheDocument();
    expect(screen.queryByRole('article', { name: 'Siam Care – Strategy & Growth' })).not.toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Whose deals'), 'everyone');
    const others = await screen.findByRole('article', { name: 'Siam Care – Strategy & Growth' });
    expect(within(others).getByText('View only')).toBeInTheDocument();
    expect(within(others).queryByLabelText(/Move .* to stage/)).not.toBeInTheDocument();
  });
});

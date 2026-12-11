import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';
import { authHandlers } from '../../../mocks/handlers/auth';
import { userHandlers } from '../../../mocks/handlers/users';
import { leaveHandlers } from '../../../mocks/handlers/leave';
import { documentHandlers, resetDocumentStore } from '../../../mocks/handlers/documents';
import { Sidebar } from '../../../components/layout/Sidebar';
import { DocumentsPage } from '../pages/DocumentsPage';

// Documents (SPEC.md, section 11). Mock users: usr-1 Danai (Member), usr-2 Michael (Member),
// usr-super Alex (Super Admin), usr-5 Pim (leave-only). doc-5 is Danai's "Only me" document.
const originalAdapter = apiClient.defaults.adapter;

const signInAs = (userId: string) => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const renderPage = (withSidebar = false) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter initialEntries={['/documents']}>
          {withSidebar && <Sidebar isOpen onClose={() => {}} />}
          <DocumentsPage />
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

const rowOf = (title: string) => screen.getByText(title).closest('tr')!;

describe('Documents', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter([...authHandlers, ...userHandlers, ...leaveHandlers, ...documentHandlers]);
    resetDocumentStore();
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
    sessionStorage.clear();
  });

  it("lists everyone's documents, and someone's 'Only me' documents only for them", async () => {
    signInAs('usr-2');
    renderPage();
    expect(await screen.findByText('Leave policy 2027')).toBeInTheDocument();
    expect(screen.getByText('Kick-off deck')).toBeInTheDocument();
    expect(screen.queryByText('My working notes')).not.toBeInTheDocument();
    // Michael uploaded the deck, so he may change it; not the policy.
    expect(within(rowOf('Kick-off deck')).getByRole('button', { name: /Edit Kick-off deck/ })).toBeInTheDocument();
    expect(within(rowOf('Leave policy 2027')).queryByRole('button', { name: /Edit/ })).not.toBeInTheDocument();
    expect(within(rowOf('Leave policy 2027')).getByRole('button', { name: /View Leave policy 2027/ })).toBeInTheDocument();
    expect(within(rowOf('Kick-off deck')).queryByRole('button', { name: /View/ })).not.toBeInTheDocument();
  });

  it('shows the owner their own Only me document', async () => {
    signInAs('usr-1');
    renderPage();
    expect(await screen.findByText('My working notes')).toBeInTheDocument();
    expect(within(rowOf('My working notes')).getByText('Only me')).toBeInTheDocument();
  });

  it('searches and filters', async () => {
    signInAs('usr-2');
    const user = userEvent.setup();
    renderPage();
    await screen.findByText('Leave policy 2027');
    await user.type(screen.getByRole('searchbox', { name: 'Search documents' }), 'two-step');
    await waitFor(() => expect(screen.queryByText('Kick-off deck')).not.toBeInTheDocument());
    expect(screen.getByText('Leave policy 2027')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Clear filters' }));
    await screen.findByText('Kick-off deck');
    await user.selectOptions(screen.getByRole('combobox', { name: 'Filter by project' }), 'Example Co due diligence');
    await waitFor(() => expect(screen.queryByText('Leave policy 2027')).not.toBeInTheDocument());
    expect(screen.getByText('Market sizing — Vietnam healthcare')).toBeInTheDocument();
    expect(screen.getByText('Kick-off deck')).toBeInTheDocument();
  });

  it('uploads a document, with the title taken from the file name', async () => {
    signInAs('usr-2');
    const user = userEvent.setup();
    renderPage();
    await screen.findByText('Leave policy 2027');
    await user.click(screen.getByRole('button', { name: 'Upload' }));
    const dialog = await screen.findByRole('dialog');
    await user.upload(within(dialog).getByLabelText('File'), new File(['hello'], 'Onboarding guide.pdf', { type: 'application/pdf' }));
    expect(within(dialog).getByLabelText(/Title/)).toHaveValue('Onboarding guide');
    await user.type(within(dialog).getByLabelText(/Project/), 'Internal policies');
    await user.type(within(dialog).getByLabelText(/Tags/), 'onboarding, HR');
    await user.click(within(dialog).getByRole('button', { name: 'Upload' }));

    expect(await screen.findByText('Uploaded "Onboarding guide".')).toBeInTheDocument();
    const row = await waitFor(() => rowOf('Onboarding guide'));
    expect(within(row).getByText('onboarding')).toBeInTheDocument();
    expect(within(row).getByRole('button', { name: /Delete Onboarding guide/ })).toBeInTheDocument();
  });

  it('refuses a file type that is not allowed', async () => {
    signInAs('usr-2');
    const user = userEvent.setup({ applyAccept: false });
    renderPage();
    await screen.findByText('Leave policy 2027');
    await user.click(screen.getByRole('button', { name: 'Upload' }));
    const dialog = await screen.findByRole('dialog');
    await user.upload(within(dialog).getByLabelText('File'), new File(['MZ'], 'setup.exe'));
    expect(within(dialog).getByText(/This file type isn't allowed/)).toBeInTheDocument();
  });

  it('shows Documents in the menu for a leave-only user', async () => {
    signInAs('usr-5');
    renderPage(true);
    expect(await screen.findByRole('link', { name: /Documents/ })).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByRole('link', { name: /Accounts/ })).not.toBeInTheDocument());
    expect(await screen.findByText('Leave policy 2027')).toBeInTheDocument();
  });

  it('shows Super Admins the space used', async () => {
    signInAs('usr-super');
    renderPage();
    expect(await screen.findByText(/5 documents · .* used\./)).toBeInTheDocument();
    expect(await screen.findByText('My working notes')).toBeInTheDocument();
  });
});

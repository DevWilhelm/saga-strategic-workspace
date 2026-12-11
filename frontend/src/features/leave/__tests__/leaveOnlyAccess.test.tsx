import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../../../context/AuthContext';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';
import { leaveHandlers, resetLeaveStore } from '../../../mocks/handlers/leave';
import { userHandlers } from '../../../mocks/handlers/users';
import { authHandlers } from '../../../mocks/handlers/auth';
import { Sidebar } from '../../../components/layout/Sidebar';
import { CrmOnlyRoute, CRM_NOT_AVAILABLE } from '../../../components/common/CrmOnlyRoute';

// Leave-only users (SPEC.md, section 10). In mock mode usr-5 (Pim) is leave-only; usr-1 (Danai) is a CRM Member.
const originalAdapter = apiClient.defaults.adapter;

const signInAs = (userId: string) => {
  sessionStorage.setItem('crm.accessToken', `mock-token.${userId}`);
  sessionStorage.setItem('dev_mock_user_id', userId);
};

const LeavePage = () => {
  const location = useLocation();
  return <p>My Leave page. {(location.state as { notice?: string } | null)?.notice}</p>;
};

const renderApp = (path: string) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AuthProvider>
        <MemoryRouter initialEntries={[path]}>
          <Sidebar isOpen onClose={() => {}} />
          <Routes>
            <Route element={<CrmOnlyRoute />}>
              <Route path="/accounts" element={<p>Accounts page</p>} />
            </Route>
            <Route path="/leave" element={<LeavePage />} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );

describe('Leave-only users', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter([...authHandlers, ...leaveHandlers, ...userHandlers]);
    resetLeaveStore();
  });
  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  it('shows a leave-only user the Leave menu only, and sends CRM addresses to My Leave', async () => {
    signInAs('usr-5');
    renderApp('/accounts');

    expect(await screen.findByText(/My Leave page\./)).toHaveTextContent(CRM_NOT_AVAILABLE);
    expect(screen.queryByText('Accounts page')).not.toBeInTheDocument();
    expect(await screen.findByRole('link', { name: /My Leave/ })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Team Calendar/ })).toBeInTheDocument();
    await waitFor(() => {
      for (const crm of ['Dashboard', 'Accounts', 'Contacts', 'Pipeline', 'Follow-ups', 'Files & Assets']) {
        expect(screen.queryByRole('link', { name: new RegExp(`^${crm}`) })).not.toBeInTheDocument();
      }
    });
  });

  it('keeps the CRM for CRM users', async () => {
    signInAs('usr-1');
    renderApp('/accounts');

    expect(await screen.findByText('Accounts page')).toBeInTheDocument();
    expect(await screen.findByRole('link', { name: /My Leave/ })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /^Accounts/ })).toBeInTheDocument();
    expect(screen.getByText('Accounts page')).toBeInTheDocument();
  });
});

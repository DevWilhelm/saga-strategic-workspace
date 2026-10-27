import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { FileListPage } from '../pages/FileListPage';
import { fileHandlers } from '../../../mocks/handlers/files';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';

const originalAdapter = apiClient.defaults.adapter;

const renderPage = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <FileListPage />
    </QueryClientProvider>
  );

describe('FileListPage', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(fileHandlers);
  });

  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter;
  });

  it('lists uploaded files from the store', async () => {
    renderPage();

    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();
    expect(screen.getByText('Invoice-Dec-23.doc')).toBeInTheDocument();
    expect(screen.getByText('My Files & Assets')).toBeInTheDocument();
    expect(screen.getByText('Attached Files')).toBeInTheDocument();
  });

  it('filters files when searching', async () => {
    const user = userEvent.setup();
    renderPage();

    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();

    const searchInput = screen.getByPlaceholderText('Search files...');
    await user.type(searchInput, 'Invoice');

    await waitFor(() => {
      expect(screen.getByText('Invoice-Dec-23.doc')).toBeInTheDocument();
      expect(screen.queryByText('Research Vol 02.pdf')).not.toBeInTheDocument();
    });
  });

  it('deletes a file after user confirmation', async () => {
    const user = userEvent.setup();
    renderPage();

    expect(await screen.findByText('Landing Page.html')).toBeInTheDocument();

    const deleteBtn = screen.getByLabelText('Delete Landing Page.html');
    await user.click(deleteBtn);

    // Confirm dialog appears
    expect(await screen.findByRole('heading', { name: 'Delete File' })).toBeInTheDocument();
    expect(screen.getByText(/Are you sure you want to permanently delete/)).toBeInTheDocument();

    const confirmBtn = screen.getByRole('button', { name: 'Delete File' });
    await user.click(confirmBtn);

    await waitFor(() => {
      expect(screen.getByText('File "Landing Page.html" deleted.')).toBeInTheDocument();
      expect(screen.queryByText('Landing Page.html')).not.toBeInTheDocument();
    });
  });

  it('renames a file through the rename modal', async () => {
    const user = userEvent.setup();
    renderPage();

    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();

    const editBtn = screen.getByLabelText('Rename Research Vol 02.pdf');
    await user.click(editBtn);

    // Modal appears
    expect(await screen.findByText('Rename File')).toBeInTheDocument();
    const input = screen.getByLabelText('File Name');

    await user.clear(input);
    await user.type(input, 'Research Vol 02 Final.pdf');

    const saveBtn = screen.getByRole('button', { name: 'Save Changes' });
    await user.click(saveBtn);

    await waitFor(() => {
      expect(screen.getByText('File renamed to "Research Vol 02 Final.pdf".')).toBeInTheDocument();
      expect(screen.getByText('Research Vol 02 Final.pdf')).toBeInTheDocument();
    });
  });
});

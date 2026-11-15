import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { FileListPage } from '../pages/FileListPage';
import { handlers } from '../../../mocks/handlers';
import { apiClient } from '../../../api/client';
import { createMswAdapter } from '../../../test/mswAdapter';

const { downloadBlob } = vi.hoisted(() => ({ downloadBlob: vi.fn() }));
vi.mock('../../import-export/utils/downloadHelper', () => ({ downloadBlob }));

const originalAdapter = apiClient.defaults.adapter;

const renderPage = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <FileListPage />
    </QueryClientProvider>
  );

describe('FileListPage', () => {
  beforeEach(() => {
    apiClient.defaults.adapter = createMswAdapter(handlers);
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

    const searchInput = screen.getByLabelText('Search files');
    await user.type(searchInput, 'Invoice');

    await waitFor(() => {
      expect(screen.getByText('Invoice-Dec-23.doc')).toBeInTheDocument();
      expect(screen.queryByText('Research Vol 02.pdf')).not.toBeInTheDocument();
    });
  });

  it('searches the account, contact and uploader too', async () => {
    const user = userEvent.setup();
    renderPage();
    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();
    const searchInput = screen.getByLabelText('Search files');

    // Invoice-Dec-23.doc is linked to Hangang Biopharma.
    await user.type(searchInput, 'hangang');
    await waitFor(() => expect(screen.queryByText('Research Vol 02.pdf')).not.toBeInTheDocument());
    expect(screen.getByText('Invoice-Dec-23.doc')).toBeInTheDocument();

    // Research Vol 02.pdf: contact Dr. Somchai Prasert, uploaded by Ploy S.
    await user.clear(searchInput);
    await user.type(searchInput, 'somchai');
    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByText('Invoice-Dec-23.doc')).not.toBeInTheDocument());

    await user.clear(searchInput);
    await user.type(searchInput, 'Elena');
    expect(await screen.findByText('React Component.zip')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByText('Research Vol 02.pdf')).not.toBeInTheDocument());
  });

  it('filters by association, uploader, size and last modified, and clears them', async () => {
    const user = userEvent.setup();
    renderPage();
    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Associated to'), 'Not linked to an account');
    await waitFor(() => expect(screen.queryByText('Research Vol 02.pdf')).not.toBeInTheDocument());
    expect(screen.getByText('Screenshot 23.jpg')).toBeInTheDocument();
    expect(screen.getByText('Landing Page.html')).toBeInTheDocument();

    // Not linked + under 1 MB: only the 512 KB page.
    await user.selectOptions(screen.getByLabelText('File size'), 'Under 1 MB');
    await waitFor(() => expect(screen.queryByText('Screenshot 23.jpg')).not.toBeInTheDocument());
    expect(screen.getByText('Landing Page.html')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Clear filters' }));
    expect(await screen.findByText('Research Vol 02.pdf')).toBeInTheDocument();

    // Modified 3 and 12 days ago; the others are older.
    await user.selectOptions(screen.getByLabelText('Last modified'), 'Last 30 days');
    await waitFor(() => expect(screen.queryByText('Screenshot 23.jpg')).not.toBeInTheDocument());
    expect(screen.getByText('Research Vol 02.pdf')).toBeInTheDocument();
    expect(screen.getByText('Invoice-Dec-23.doc')).toBeInTheDocument();

    await user.selectOptions(await screen.findByLabelText('Uploaded by'), 'Danai K.');
    await waitFor(() => expect(screen.queryByText('Research Vol 02.pdf')).not.toBeInTheDocument());
    expect(screen.getByText('Invoice-Dec-23.doc')).toBeInTheDocument();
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

  it('opens preview dialog when file is chosen and saves with account and contact', async () => {
    const user = userEvent.setup();
    renderPage();

    const file = new File(['Contract Agreement Sample Text'], 'Contract_2026.pdf', {
      type: 'application/pdf',
    });

    const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
    expect(fileInput).toBeInTheDocument();

    await user.upload(fileInput, file);

    // Preview dialog should now be visible
    expect(await screen.findByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('Preview & Assign File')).toBeInTheDocument();
    expect(screen.getByText('Contract_2026.pdf')).toBeInTheDocument();
    expect(screen.getByText('PDF Document')).toBeInTheDocument();

    // Select account and contact pickers are present
    const accountSelect = screen.getByLabelText('Account');
    expect(accountSelect).toBeInTheDocument();
    const contactSelect = screen.getByLabelText('Contact');
    expect(contactSelect).toBeInTheDocument();

    const saveButton = screen.getByRole('button', { name: 'Save & Upload' });
    await user.click(saveButton);

    await waitFor(() => {
      expect(
        screen.getByText('File "Contract_2026.pdf" uploaded and assigned successfully.')
      ).toBeInTheDocument();
    });
  });

  describe('view and download (the API needs the sign-in token, so no plain links)', () => {
    const fakeTab = () => ({ opener: {} as unknown, location: { href: '' }, close: vi.fn() });
    let createObjectURL: ReturnType<typeof vi.fn>;

    beforeEach(() => {
      downloadBlob.mockClear();
      createObjectURL = vi.fn(() => 'blob:preview');
      Object.assign(URL, { createObjectURL, revokeObjectURL: vi.fn() });
    });

    afterEach(() => {
      vi.restoreAllMocks();
    });

    it('downloads the file through the API', async () => {
      const user = userEvent.setup();
      renderPage();
      await user.click(await screen.findByRole('button', { name: 'Download Invoice-Dec-23.doc' }));

      await waitFor(() => expect(downloadBlob).toHaveBeenCalledTimes(1));
      const [blob, name] = downloadBlob.mock.calls[0];
      expect(blob).toBeInstanceOf(Blob);
      expect(name).toBe('Invoice-Dec-23.doc');
    });

    it('previews an image in a new tab from a blob URL', async () => {
      const tab = fakeTab();
      const open = vi.spyOn(window, 'open').mockReturnValue(tab as unknown as Window);
      const user = userEvent.setup();
      renderPage();
      await user.click(await screen.findByRole('button', { name: 'View Screenshot 23.jpg' }));

      await waitFor(() => expect(tab.location.href).toBe('blob:preview'));
      expect(open).toHaveBeenCalledWith('', '_blank');
      expect(tab.opener).toBeNull();
      expect((createObjectURL.mock.calls[0][0] as Blob).type).toBe('image/jpeg');
      expect(downloadBlob).not.toHaveBeenCalled();
    });

    it('downloads instead of previewing types the browser could not show safely', async () => {
      const open = vi.spyOn(window, 'open');
      const user = userEvent.setup();
      renderPage();
      await user.click(await screen.findByRole('button', { name: 'View React Component.zip' }));

      await waitFor(() => expect(downloadBlob).toHaveBeenCalledTimes(1));
      expect(downloadBlob.mock.calls[0][1]).toBe('React Component.zip');
      expect(open).not.toHaveBeenCalled();
    });
  });
});

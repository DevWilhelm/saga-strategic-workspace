import { http, HttpResponse, delay } from 'msw';
import type { FileAsset, PaginatedFilesResponse } from '../../types/file';
import { mswFormDataStore } from '../../test/mswAdapter';
import { mockStore } from '../store';
import { addDaysISO, todayISO } from '../../utils/dates';

// Uploader and links come from mockStore, so names match the rest of the app
// and the Files page filters can use real user and account ids.
const uploaderFields = (userId: string) => {
  const user = mockStore.users.find((u) => u.id === userId);
  return {
    userId,
    uploadedBy: user?.name ?? 'Unknown user',
    uploadedByEmail: user?.email ?? null,
    uploadedByAvatar: user?.photoUrl ?? null,
  };
};

const linkFields = (accountId?: string | null, contactId?: string | null) => ({
  accountId: accountId || null,
  accountName: mockStore.accounts.find((a) => a.id === accountId)?.name ?? null,
  contactId: contactId || null,
  contactName: mockStore.contacts.find((c) => c.id === contactId)?.name ?? null,
});

// Seed dates are days before today, so the Last modified filter has something to show.
const daysAgo = (days: number) => `${addDaysISO(todayISO(), -days)}T10:00:00Z`;

const seedFile = (
  id: string,
  fileName: string,
  fileSize: number,
  formattedSize: string,
  contentType: string,
  userId: string,
  ageDays: number,
  accountId: string | null = null,
  contactId: string | null = null
): FileAsset => ({
  id,
  fileName,
  fileUrl: `/api/files/${id}/view`,
  downloadUrl: `/api/files/${id}/download`,
  fileSize,
  formattedSize,
  contentType,
  ...uploaderFields(userId),
  ...linkFields(accountId, contactId),
  createdAt: daysAgo(ageDays),
  updatedAt: daysAgo(ageDays),
});

const INITIAL_FILES: FileAsset[] = [
  seedFile('f1a1a1a1-1111-4111-8111-111111111111', 'Research Vol 02.pdf', 26214400, '25.0 MB', 'application/pdf', 'usr-ploy', 3, 'acc-001', 'cnt-001'),
  seedFile('f2b2b2b2-2222-4222-8222-222222222222', 'Invoice-Dec-23.doc', 1258291, '1.2 MB', 'application/msword', 'usr-1', 12, 'acc-002'),
  seedFile('f3c3c3c3-3333-4333-8333-333333333333', 'Screenshot 23.jpg', 892344320, '851.0 MB', 'image/jpeg', 'usr-2', 40),
  seedFile('f4d4d4d4-4444-4444-8444-444444444444', 'React Component.zip', 1342177280, '1.25 GB', 'application/zip', 'usr-3', 100),
  seedFile('f5e5e5e5-5555-4555-8555-555555555555', 'Landing Page.html', 524288, '512.0 KB', 'text/html', 'usr-4', 400),
];

let files: FileAsset[] = [...INITIAL_FILES];

// A deleted account leaves its files in place, no longer linked to it.
export const unlinkFilesFromAccount = (accountId: string) => {
  files = files.map((f) => (f.accountId === accountId ? { ...f, accountId: null, accountName: null, contactId: null, contactName: null } : f));
};

export const fileHandlers = [
  // GET /api/files
  http.get('*/api/files', async ({ request }) => {
    await delay(100);
    const url = new URL(request.url);
    const q = url.searchParams.get('q')?.toLowerCase() || '';
    const userId = url.searchParams.get('userId');
    const accountId = url.searchParams.get('accountId');
    const linked = url.searchParams.get('linked');
    const minSize = url.searchParams.get('minSize');
    const maxSize = url.searchParams.get('maxSize');
    const modifiedFrom = url.searchParams.get('modifiedFrom');
    const page = parseInt(url.searchParams.get('page') || '0', 10);
    const size = parseInt(url.searchParams.get('size') || '10', 10);

    let filtered = files;
    if (q) {
      filtered = filtered.filter(
        (f) =>
          f.fileName.toLowerCase().includes(q) ||
          f.uploadedBy.toLowerCase().includes(q) ||
          (f.uploadedByEmail && f.uploadedByEmail.toLowerCase().includes(q)) ||
          (f.accountName && f.accountName.toLowerCase().includes(q)) ||
          (f.contactName && f.contactName.toLowerCase().includes(q))
      );
    }
    filtered = filtered
      .filter((f) => !userId || f.userId === userId)
      .filter((f) => !accountId || f.accountId === accountId)
      .filter((f) => linked !== 'false' || !f.accountId)
      .filter((f) => linked !== 'true' || !!f.accountId)
      .filter((f) => minSize === null || f.fileSize >= Number(minSize))
      .filter((f) => maxSize === null || f.fileSize < Number(maxSize))
      .filter((f) => !modifiedFrom || (f.updatedAt || f.createdAt).slice(0, 10) >= modifiedFrom);

    const totalElements = filtered.length;
    const totalPages = Math.max(1, Math.ceil(totalElements / size));
    const start = page * size;
    const content = filtered.slice(start, start + size);

    const response: PaginatedFilesResponse = {
      content,
      page,
      size,
      totalElements,
      totalPages,
    };

    return HttpResponse.json(response);
  }),

  // GET /api/files/my
  http.get('*/api/files/my', async () => {
    await delay(100);
    return HttpResponse.json(files);
  }),

  // POST /api/files/upload
  http.post('*/api/files/upload', async ({ request }) => {
    await delay(200);
    const formId = request.headers.get('x-msw-form-id');
    let formData: FormData | null;
    if (formId && mswFormDataStore.has(formId)) {
      formData = mswFormDataStore.get(formId)!;
      mswFormDataStore.delete(formId);
    } else {
      try {
        formData = await request.formData();
      } catch {
        formData = null;
      }
    }
    if (!formData) {
      return new HttpResponse(null, { status: 400 });
    }
    const uploaded = formData.get('file');
    const accountId = formData.get('accountId') as string | null;
    const contactId = formData.get('contactId') as string | null;

    const fileName = uploaded instanceof File ? uploaded.name : 'uploaded_file.bin';
    const fileSize = uploaded instanceof File ? uploaded.size : 1024;
    const contentType = uploaded instanceof File ? uploaded.type : 'application/octet-stream';
    const id = `f-${Date.now()}`;

    const newFile: FileAsset = {
      id,
      fileName,
      fileUrl: `/api/files/${id}/view`,
      downloadUrl: `/api/files/${id}/download`,
      fileSize,
      formattedSize: `${(fileSize / (1024 * 1024)).toFixed(1)} MB`,
      contentType,
      ...uploaderFields(mockStore.getCurrentMockUserId()),
      ...linkFields(accountId, contactId),
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    };

    files.unshift(newFile);
    return HttpResponse.json(newFile, { status: 201 });
  }),

  // POST /api/files/upload-multiple
  http.post('*/api/files/upload-multiple', async ({ request }) => {
    await delay(200);
    const formId = request.headers.get('x-msw-form-id');
    const formData = (formId ? mswFormDataStore.get(formId) : null) || (await request.formData());
    if (formId) mswFormDataStore.delete(formId);
    const uploadedList = formData.getAll('files');
    const accountId = formData.get('accountId') as string | null;
    const contactId = formData.get('contactId') as string | null;

    const createdList: FileAsset[] = [];
    for (const item of uploadedList) {
      const fileName = item instanceof File ? item.name : 'batch_file.bin';
      const fileSize = item instanceof File ? item.size : 1024;
      const contentType = item instanceof File ? item.type : 'application/octet-stream';
      const id = `f-${Date.now()}-${Math.random().toString(36).substr(2, 5)}`;

      const newFile: FileAsset = {
        id,
        fileName,
        fileUrl: `/api/files/${id}/view`,
        downloadUrl: `/api/files/${id}/download`,
        fileSize,
        formattedSize: `${(fileSize / (1024 * 1024)).toFixed(1)} MB`,
        contentType,
        ...uploaderFields(mockStore.getCurrentMockUserId()),
        ...linkFields(accountId, contactId),
        createdAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
      };

      files.unshift(newFile);
      createdList.push(newFile);
    }

    return HttpResponse.json(createdList, { status: 201 });
  }),

  // GET /api/files/:id/view and /download. Mock files have no stored bytes, so this returns a
  // short text placeholder with the file's own type.
  http.get('*/api/files/:id/:disposition', async ({ params }) => {
    await delay(100);
    const disposition = params.disposition as string;
    if (disposition !== 'view' && disposition !== 'download') return undefined;
    const file = files.find((f) => f.id === params.id);
    if (!file) {
      return new HttpResponse(null, { status: 404 });
    }
    return new HttpResponse(`Mock contents of ${file.fileName}`, {
      headers: { 'Content-Type': file.contentType || 'application/octet-stream' },
    });
  }),

  // PATCH /api/files/:id
  http.patch('*/api/files/:id', async ({ params, request }) => {
    await delay(100);
    const id = params.id as string;
    const body = (await request.json()) as { fileName: string };

    const file = files.find((f) => f.id === id);
    if (!file) {
      return new HttpResponse(null, { status: 404 });
    }

    file.fileName = body.fileName;
    file.updatedAt = new Date().toISOString();
    return HttpResponse.json(file);
  }),

  // DELETE /api/files/:id
  http.delete('*/api/files/:id', async ({ params }) => {
    await delay(100);
    const id = params.id as string;
    files = files.filter((f) => f.id !== id);
    return new HttpResponse(null, { status: 204 });
  }),
];


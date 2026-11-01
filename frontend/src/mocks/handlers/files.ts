import { http, HttpResponse, delay } from 'msw';
import type { FileAsset, PaginatedFilesResponse } from '../../types/file';
import { mswFormDataStore } from '../../test/mswAdapter';

const INITIAL_FILES: FileAsset[] = [
  {
    id: 'f1a1a1a1-1111-4111-8111-111111111111',
    fileName: 'Research Vol 02.pdf',
    fileUrl: '/api/files/f1a1a1a1-1111-4111-8111-111111111111/view',
    downloadUrl: '/api/files/f1a1a1a1-1111-4111-8111-111111111111/download',
    fileSize: 26214400,
    formattedSize: '25.0 MB',
    contentType: 'application/pdf',
    userId: 'u1111111-1111-4111-8111-111111111111',
    uploadedBy: 'Azunyan Senpai',
    uploadedByEmail: 'azunyan@gmail.com',
    uploadedByAvatar: null,
    accountId: 'acc-1',
    accountName: 'Saga Strategic Holdings',
    contactId: 'ct-1',
    contactName: 'Jane Doe',
    createdAt: '2025-08-04T10:00:00Z',
    updatedAt: '2025-08-04T10:00:00Z',
  },
  {
    id: 'f2b2b2b2-2222-4222-8222-222222222222',
    fileName: 'Invoice-Dec-23.doc',
    fileUrl: '/api/files/f2b2b2b2-2222-4222-8222-222222222222/view',
    downloadUrl: '/api/files/f2b2b2b2-2222-4222-8222-222222222222/download',
    fileSize: 1258291,
    formattedSize: '1.2 MB',
    contentType: 'application/msword',
    userId: 'u2222222-2222-4222-8222-222222222222',
    uploadedBy: 'X_AE_B-22',
    uploadedByEmail: 'xae23@gmail.com',
    uploadedByAvatar: null,
    accountId: 'acc-2',
    accountName: 'Global Corp',
    contactId: null,
    contactName: null,
    createdAt: '2025-08-04T14:30:00Z',
    updatedAt: '2025-08-04T14:30:00Z',
  },
  {
    id: 'f3c3c3c3-3333-4333-8333-333333333333',
    fileName: 'Screenshot 23.jpg',
    fileUrl: '/api/files/f3c3c3c3-3333-4333-8333-333333333333/view',
    downloadUrl: '/api/files/f3c3c3c3-3333-4333-8333-333333333333/download',
    fileSize: 892344320,
    formattedSize: '851.0 MB',
    contentType: 'image/jpeg',
    userId: 'u3333333-3333-4333-8333-333333333333',
    uploadedBy: 'B_AE_B-97',
    uploadedByEmail: 'xae97@gmail.com',
    uploadedByAvatar: null,
    accountId: null,
    accountName: null,
    contactId: null,
    contactName: null,
    createdAt: '2025-08-06T09:15:00Z',
    updatedAt: '2025-08-06T09:15:00Z',
  },
  {
    id: 'f4d4d4d4-4444-4444-8444-444444444444',
    fileName: 'React Component.zip',
    fileUrl: '/api/files/f4d4d4d4-4444-4444-8444-444444444444/view',
    downloadUrl: '/api/files/f4d4d4d4-4444-4444-8444-444444444444/download',
    fileSize: 1342177280,
    formattedSize: '1.25 GB',
    contentType: 'application/zip',
    userId: 'u4444444-4444-4444-8444-444444444444',
    uploadedBy: 'Vermilion Gray',
    uploadedByEmail: 'vgray24@gmail.com',
    uploadedByAvatar: null,
    accountId: null,
    accountName: null,
    contactId: null,
    contactName: null,
    createdAt: '2025-08-06T16:20:00Z',
    updatedAt: '2025-08-06T16:20:00Z',
  },
  {
    id: 'f5e5e5e5-5555-4555-8555-555555555555',
    fileName: 'Landing Page.html',
    fileUrl: '/api/files/f5e5e5e5-5555-4555-8555-555555555555/view',
    downloadUrl: '/api/files/f5e5e5e5-5555-4555-8555-555555555555/download',
    fileSize: 524288,
    formattedSize: '512.0 KB',
    contentType: 'text/html',
    userId: 'u5555555-5555-4555-8555-555555555555',
    uploadedBy: 'Osack Babama',
    uploadedByEmail: 'obabana@gmail.com',
    uploadedByAvatar: null,
    accountId: null,
    accountName: null,
    contactId: null,
    contactName: null,
    createdAt: '2025-10-16T11:45:00Z',
    updatedAt: '2025-10-16T11:45:00Z',
  },
];

let files: FileAsset[] = [...INITIAL_FILES];

export const fileHandlers = [
  // GET /api/files
  http.get('*/api/files', async ({ request }) => {
    await delay(100);
    const url = new URL(request.url);
    const q = url.searchParams.get('q')?.toLowerCase() || '';
    const page = parseInt(url.searchParams.get('page') || '0', 10);
    const size = parseInt(url.searchParams.get('size') || '10', 10);

    let filtered = files;
    if (q) {
      filtered = filtered.filter(
        (f) =>
          f.fileName.toLowerCase().includes(q) ||
          f.uploadedBy.toLowerCase().includes(q) ||
          (f.uploadedByEmail && f.uploadedByEmail.toLowerCase().includes(q))
      );
    }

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
    let formData: FormData | null = null;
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
      userId: 'u-current',
      uploadedBy: 'Current User',
      uploadedByEmail: 'current@sagasia.com',
      uploadedByAvatar: null,
      accountId: accountId || null,
      accountName: accountId ? 'Strategic Partner Inc' : null,
      contactId: contactId || null,
      contactName: contactId ? 'Jane Doe' : null,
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
        userId: 'u-current',
        uploadedBy: 'Current User',
        uploadedByEmail: 'current@sagasia.com',
        uploadedByAvatar: null,
        accountId: accountId || null,
        accountName: accountId ? 'Strategic Partner Inc' : null,
        contactId: contactId || null,
        contactName: contactId ? 'Jane Doe' : null,
        createdAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
      };

      files.unshift(newFile);
      createdList.push(newFile);
    }

    return HttpResponse.json(createdList, { status: 201 });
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


import { http, HttpResponse, delay } from 'msw';
import { mockStore } from '../store';
import { mswFormDataStore } from '../../test/mswAdapter';
import type { CompanyDocument, DocumentFileType, DocumentVisibility } from '../../types/document';

// Mock of /api/documents (SPEC.md, section 11) with the same rules as the backend, kept in memory.

type Stored = Omit<CompanyDocument, 'canEdit' | 'previewable' | 'uploadedByName'> & { content: Blob };

const BY_EXTENSION: Record<string, DocumentFileType> = {
  pdf: 'PDF', doc: 'WORD', docx: 'WORD', xls: 'EXCEL', xlsx: 'EXCEL', csv: 'EXCEL', ppt: 'POWERPOINT', pptx: 'POWERPOINT',
  png: 'IMAGE', jpg: 'IMAGE', jpeg: 'IMAGE', gif: 'IMAGE', webp: 'IMAGE', txt: 'TEXT', zip: 'ZIP',
};
const PREVIEWABLE: DocumentFileType[] = ['PDF', 'IMAGE'];
const typeOf = (name: string) => BY_EXTENSION[name.split('.').pop()?.toLowerCase() ?? ''];

const seed = (): Stored[] => {
  const at = (d: string) => `${d}T09:00:00Z`;
  const make = (id: string, title: string, fileName: string, project: string | null, tags: string[], by: string, date: string,
    visibility: DocumentVisibility = 'EVERYONE', description: string | null = null): Stored => ({
    id, title, fileName, project, tags, visibility, description,
    contentType: 'application/octet-stream', fileType: typeOf(fileName), fileSize: 120_000 + id.length * 1000,
    uploadedById: by, createdAt: at(date), updatedAt: at(date), fileUpdatedAt: at(date), content: new Blob([title]),
  });
  return [
    make('doc-1', 'Leave policy 2027', 'Leave policy 2027.pdf', 'Internal policies', ['policy', 'HR'], 'usr-super', '2026-11-02', 'EVERYONE', 'Personal, Annual and Sick Leave, with the two-step approval.'),
    make('doc-2', 'Proposal template', 'Proposal template.docx', 'Templates', ['template', 'proposal'], 'usr-ploy', '2026-11-10'),
    make('doc-3', 'Market sizing — Vietnam healthcare', 'VN healthcare sizing.xlsx', 'Example Co due diligence', ['analysis'], 'usr-1', '2026-11-25'),
    make('doc-4', 'Kick-off deck', 'Kick-off.pptx', 'Example Co due diligence', ['presentation'], 'usr-2', '2026-12-01'),
    make('doc-5', 'My working notes', 'notes.txt', null, [], 'usr-1', '2026-12-05', 'ONLY_ME'),
  ];
};

let documents: Stored[] = seed();

// Tests call this so each test starts from the sample documents.
export const resetDocumentStore = () => {
  documents = seed();
};

const me = () => mockStore.getCurrentMockUser();
const isSuper = () => me().role === 'SUPER_ADMIN';
const canSee = (d: Stored) => d.visibility === 'EVERYONE' || d.uploadedById === me().id || isSuper();
const canEdit = (d: Stored) => d.uploadedById === me().id || isSuper();
const nameOf = (id: string) => mockStore.users.find((u) => u.id === id)?.name ?? 'Unknown';
const toResponse = (d: Stored): CompanyDocument => {
  const { content: _content, ...rest } = d;
  void _content;
  return { ...rest, uploadedByName: nameOf(d.uploadedById), canEdit: canEdit(d), previewable: PREVIEWABLE.includes(d.fileType) };
};
const err = (status: number, message: string, field?: string) =>
  HttpResponse.json({ status, message, ...(field ? { errors: [{ field, message }] } : {}) }, { status });
const NOT_FOUND = () => err(404, 'Document not found.');
const TYPES_ALLOWED = "This file type isn't allowed. Use PDF, Word, Excel, PowerPoint, an image (PNG, JPG, GIF, WebP), text, CSV or ZIP.";

const cleanTags = (tags: string[]) => [
  ...new Map(tags.flatMap((t) => t.split(',')).map((t) => t.trim()).filter(Boolean).map((t) => [t.toLowerCase(), t])).values(),
];

const readForm = async (request: Request): Promise<FormData | null> => {
  const formId = request.headers.get('x-msw-form-id');
  if (formId && mswFormDataStore.has(formId)) {
    const form = mswFormDataStore.get(formId)!;
    mswFormDataStore.delete(formId);
    return form;
  }
  try {
    return await request.formData();
  } catch {
    return null;
  }
};

export const documentHandlers = [
  http.get('*/api/documents/projects', () =>
    HttpResponse.json([...new Set(documents.filter(canSee).map((d) => d.project).filter(Boolean) as string[])].sort((a, b) => a.localeCompare(b)))
  ),
  http.get('*/api/documents/tags', () =>
    HttpResponse.json(cleanTags(documents.filter(canSee).flatMap((d) => d.tags)).sort((a, b) => a.localeCompare(b)))
  ),
  http.get('*/api/documents/storage', () =>
    isSuper()
      ? HttpResponse.json({ documents: documents.length, totalBytes: documents.reduce((t, d) => t + d.fileSize, 0) })
      : err(403, 'Only Super Admins can see the total space used.')
  ),

  http.get('*/api/documents', async ({ request }) => {
    await delay(120);
    const url = new URL(request.url);
    const p = (k: string) => url.searchParams.get(k);
    const q = p('q')?.trim().toLowerCase();
    let rows = documents.filter(canSee);
    if (q) {
      rows = rows.filter((d) =>
        [d.title, d.fileName, d.description ?? '', d.project ?? '', d.tags.join(','), nameOf(d.uploadedById)].some((v) => v.toLowerCase().includes(q))
      );
    }
    if (p('project')) rows = rows.filter((d) => d.project?.toLowerCase() === p('project')!.toLowerCase());
    if (p('tag')) rows = rows.filter((d) => d.tags.some((t) => t.toLowerCase() === p('tag')!.toLowerCase()));
    if (p('type')) rows = rows.filter((d) => d.fileType === p('type'));
    const owner = p('mine') === 'true' ? me().id : p('uploadedBy');
    if (owner) rows = rows.filter((d) => d.uploadedById === owner);
    const sort = p('sort') ?? 'createdAt,desc';
    rows = [...rows].sort((a, b) => {
      if (sort === 'title,asc') return a.title.localeCompare(b.title);
      if (sort === 'title,desc') return b.title.localeCompare(a.title);
      if (sort === 'size,desc') return b.fileSize - a.fileSize;
      if (sort === 'size,asc') return a.fileSize - b.fileSize;
      if (sort === 'createdAt,asc') return a.createdAt.localeCompare(b.createdAt);
      return b.createdAt.localeCompare(a.createdAt);
    });
    const page = Number(p('page') ?? 0);
    const size = Number(p('size') ?? 20);
    return HttpResponse.json({
      content: rows.slice(page * size, page * size + size).map(toResponse),
      page,
      size,
      totalElements: rows.length,
      totalPages: Math.max(1, Math.ceil(rows.length / size)),
    });
  }),

  http.post('*/api/documents', async ({ request }) => {
    await delay(200);
    const form = await readForm(request);
    const file = form?.get('file');
    if (!(file instanceof Blob) || file.size === 0) return err(400, 'Choose a file to upload.', 'file');
    const fileName = (file as File).name ?? 'file';
    const fileType = typeOf(fileName);
    if (!fileType) return err(400, TYPES_ALLOWED, 'file');
    const str = (k: string) => (form!.get(k) as string | null)?.trim() || null;
    const title = str('title') ?? fileName.replace(/\.[^.]+$/, '');
    if (title.length > 200) return err(400, 'Keep the title under 200 characters.', 'title');
    const now = new Date().toISOString();
    const stored: Stored = {
      id: `doc-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      title,
      description: str('description'),
      project: str('project'),
      tags: cleanTags(form!.getAll('tags') as string[]),
      visibility: (str('visibility') as DocumentVisibility | null) ?? 'EVERYONE',
      fileName,
      contentType: file.type || 'application/octet-stream',
      fileType,
      fileSize: file.size,
      uploadedById: me().id,
      createdAt: now,
      updatedAt: now,
      fileUpdatedAt: now,
      content: file,
    };
    documents.push(stored);
    return HttpResponse.json(toResponse(stored), { status: 201 });
  }),

  http.patch('*/api/documents/:id', async ({ params, request }) => {
    await delay(150);
    const d = documents.find((x) => x.id === params.id);
    if (!d || !canSee(d)) return NOT_FOUND();
    if (!canEdit(d)) return err(403, 'Only the person who uploaded this document, or a Super Admin, can change it.');
    const body = (await request.json()) as Partial<{ title: string; description: string; project: string; tags: string[]; visibility: DocumentVisibility }>;
    if (body.title !== undefined && !body.title.trim()) return err(400, 'Enter a title.', 'title');
    if (body.title !== undefined) d.title = body.title.trim();
    if (body.description !== undefined) d.description = body.description.trim() || null;
    if (body.project !== undefined) d.project = body.project.trim() || null;
    if (body.tags !== undefined) d.tags = cleanTags(body.tags);
    if (body.visibility) d.visibility = body.visibility;
    d.updatedAt = new Date().toISOString();
    return HttpResponse.json(toResponse(d));
  }),

  http.put('*/api/documents/:id/file', async ({ params, request }) => {
    await delay(200);
    const d = documents.find((x) => x.id === params.id);
    if (!d || !canSee(d)) return NOT_FOUND();
    if (!canEdit(d)) return err(403, 'Only the person who uploaded this document, or a Super Admin, can change it.');
    const form = await readForm(request);
    const file = form?.get('file');
    if (!(file instanceof Blob) || file.size === 0) return err(400, 'Choose a file to upload.', 'file');
    const fileName = (file as File).name ?? 'file';
    const fileType = typeOf(fileName);
    if (!fileType) return err(400, TYPES_ALLOWED, 'file');
    Object.assign(d, { fileName, fileType, fileSize: file.size, contentType: file.type || 'application/octet-stream', content: file, fileUpdatedAt: new Date().toISOString() });
    return HttpResponse.json(toResponse(d));
  }),

  http.delete('*/api/documents/:id', ({ params }) => {
    const d = documents.find((x) => x.id === params.id);
    if (!d || !canSee(d)) return NOT_FOUND();
    if (!canEdit(d)) return err(403, 'Only the person who uploaded this document, or a Super Admin, can change it.');
    documents = documents.filter((x) => x.id !== d.id);
    return new HttpResponse(null, { status: 204 });
  }),

  http.get('*/api/documents/:id/:disposition', ({ params }) => {
    const d = documents.find((x) => x.id === params.id);
    if (!d || !canSee(d)) return NOT_FOUND();
    const inline = params.disposition === 'view' && PREVIEWABLE.includes(d.fileType);
    return new HttpResponse(d.content, {
      headers: {
        'Content-Type': inline ? d.contentType : 'application/octet-stream',
        'Content-Disposition': `${inline ? 'inline' : 'attachment'}; filename="${d.fileName}"`,
      },
    });
  }),
];

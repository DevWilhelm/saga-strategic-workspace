import { http, HttpResponse, delay } from 'msw';
import { mockStore } from '../store';
import { conflictError, countOf, stillActiveError } from './lookupHelpers';
import { pipelineStore } from './opportunities';
import type {
  BusinessLineListItem,
  BusinessLineOption,
  CreateBusinessLineDTO,
  UpdateBusinessLineDTO,
  PaginatedBusinessLinesResponse,
} from '../../features/business-lines/types';
import type { BusinessLine as BusinessLineEntity } from '../../features/business-lines/types';

const getTodayDateStr = (): string => {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
};

export const businessLineHandlers = [
  // 1. GET /api/business-lines (Paginated list with search, filter, sort) - SUPER_ADMIN, ADMIN
  http.get('*/api/business-lines', async ({ request }) => {
    await delay(120);
    const currentUser = mockStore.getCurrentMockUser();

    // Role check: Only SUPER_ADMIN and ADMIN are allowed
    if (currentUser.role !== 'SUPER_ADMIN' && currentUser.role !== 'ADMIN') {
      return HttpResponse.json(
        {
          status: 403,
          error: 'Forbidden',
          message: 'You do not have permission to access services management.',
        },
        { status: 403 }
      );
    }

    const url = new URL(request.url);
    const q = url.searchParams.get('q')?.trim().toLowerCase() || '';
    const status = url.searchParams.get('status');
    const hasDealSideParam = url.searchParams.get('hasDealSide');
    const page = Math.max(0, parseInt(url.searchParams.get('page') || '0', 10));
    const size = Math.min(100, Math.max(1, parseInt(url.searchParams.get('size') || '10', 10)));
    const sortParam = url.searchParams.get('sort') || 'name,asc';

    // Filter business lines
    const filtered = mockStore.businessLines.filter((bl) => {
      if (q) {
        const matchesName = bl.name.toLowerCase().includes(q);
        const matchesDesc = bl.description?.toLowerCase().includes(q) ?? false;
        if (!matchesName && !matchesDesc) return false;
      }

      if (status && status !== 'ALL' && bl.status !== status) {
        return false;
      }

      if (hasDealSideParam && hasDealSideParam !== 'ALL') {
        const wantDealSide = hasDealSideParam === 'true' || hasDealSideParam === 'ENABLED';
        if (bl.hasDealSide !== wantDealSide) return false;
      }

      return true;
    });

    // Attach dynamic accountCount
    const enriched: BusinessLineListItem[] = filtered.map((bl) => {
      const accountCount = mockStore.accounts.filter((a) => a.businessLineId === bl.id).length;
      return {
        ...bl,
        accountCount,
      };
    });

    // Sorting
    const [sortField = 'name', sortDirection = 'asc'] = sortParam.split(',');
    enriched.sort((a, b) => {
      let comparison = 0;
      if (sortField === 'name') {
        comparison = a.name.localeCompare(b.name);
      } else if (sortField === 'updatedDate') {
        comparison = (a.updatedDate || '').localeCompare(b.updatedDate || '');
      } else if (sortField === 'accountCount') {
        comparison = a.accountCount - b.accountCount;
      }
      return sortDirection.toLowerCase() === 'desc' ? -comparison : comparison;
    });

    const totalElements = enriched.length;
    const totalPages = Math.ceil(totalElements / size);
    const content = enriched.slice(page * size, (page + 1) * size);

    const response: PaginatedBusinessLinesResponse = {
      content,
      page,
      size,
      totalElements,
      totalPages,
    };

    return HttpResponse.json(response);
  }),

  // 2. GET /api/business-lines/options (Dropdown lookups - all authenticated users including MEMBER)
  http.get('*/api/business-lines/options', async () => {
    await delay(80);
    const activeLines: BusinessLineOption[] = mockStore.businessLines
      .filter((bl) => bl.status === 'ACTIVE')
      .map((bl) => ({
        id: bl.id,
        name: bl.name,
        hasDealSide: bl.hasDealSide,
        usesFaPipeline: bl.usesFaPipeline,
      }));

    return HttpResponse.json(activeLines);
  }),

  // 3. GET /api/business-lines/:id
  http.get('*/api/business-lines/:id', async ({ params }) => {
    await delay(80);
    const { id } = params;
    const bl = mockStore.businessLines.find((b) => b.id === id);

    if (!bl) {
      return HttpResponse.json(
        { status: 404, error: 'Not Found', message: `Service with id '${id}' not found` },
        { status: 404 }
      );
    }

    const accountCount = mockStore.accounts.filter((a) => a.businessLineId === bl.id).length;
    const item: BusinessLineListItem = {
      ...bl,
      accountCount,
    };

    return HttpResponse.json(item);
  }),

  // 4. POST /api/business-lines (Create business line)
  http.post('*/api/business-lines', async ({ request }) => {
    await delay(150);
    const currentUser = mockStore.getCurrentMockUser();

    if (currentUser.role !== 'SUPER_ADMIN' && currentUser.role !== 'ADMIN') {
      return HttpResponse.json(
        { status: 403, error: 'Forbidden', message: 'You do not have permission to create services.' },
        { status: 403 }
      );
    }

    const body = (await request.json()) as CreateBusinessLineDTO;
    const errors: Array<{ field: string; message: string }> = [];

    if (!body.name || !body.name.trim()) {
      errors.push({ field: 'name', message: 'Service name is required' });
    } else if (body.name.trim().length > 100) {
      errors.push({ field: 'name', message: 'Service name must not exceed 100 characters' });
    }

    if (body.description && body.description.length > 500) {
      errors.push({ field: 'description', message: 'Description must not exceed 500 characters' });
    }

    if (errors.length > 0) {
      return HttpResponse.json(
        { status: 400, error: 'Bad Request', message: 'Validation failed', errors },
        { status: 400 }
      );
    }

    // Check duplicate name (case-insensitive)
    const lowerName = body.name.trim().toLowerCase();
    const isDuplicate = mockStore.businessLines.some(
      (bl) => bl.name.trim().toLowerCase() === lowerName
    );

    if (isDuplicate) {
      return HttpResponse.json(
        {
          status: 409,
          error: 'Conflict',
          message: 'A service with this name already exists',
          errors: [{ field: 'name', message: 'Service name already exists' }],
        },
        { status: 409 }
      );
    }

    const todayStr = getTodayDateStr();
    const newLine: BusinessLineEntity = {
      id: `bl-${Date.now()}`,
      name: body.name.trim(),
      description: body.description ? body.description.trim() : null,
      status: body.status || 'ACTIVE',
      hasDealSide: Boolean(body.hasDealSide),
      createdBy: currentUser.id,
      createdDate: todayStr,
      updatedBy: currentUser.id,
      updatedDate: todayStr,
    };

    mockStore.businessLines.unshift(newLine);
    return HttpResponse.json(newLine, { status: 201 });
  }),

  // 5. PUT /api/business-lines/:id (Update business line)
  http.put('*/api/business-lines/:id', async ({ params, request }) => {
    await delay(150);
    const currentUser = mockStore.getCurrentMockUser();

    if (currentUser.role !== 'SUPER_ADMIN' && currentUser.role !== 'ADMIN') {
      return HttpResponse.json(
        { status: 403, error: 'Forbidden', message: 'You do not have permission to edit services.' },
        { status: 403 }
      );
    }

    const { id } = params;
    const index = mockStore.businessLines.findIndex((b) => b.id === id);

    if (index === -1) {
      return HttpResponse.json(
        { status: 404, error: 'Not Found', message: `Service with id '${id}' not found` },
        { status: 404 }
      );
    }

    const existing = mockStore.businessLines[index];
    const body = (await request.json()) as UpdateBusinessLineDTO;
    const errors: Array<{ field: string; message: string }> = [];

    if (body.name !== undefined) {
      if (!body.name.trim()) {
        errors.push({ field: 'name', message: 'Service name cannot be empty' });
      } else if (body.name.trim().length > 100) {
        errors.push({ field: 'name', message: 'Service name must not exceed 100 characters' });
      }
    }

    if (body.description !== undefined && body.description && body.description.length > 500) {
      errors.push({ field: 'description', message: 'Description must not exceed 500 characters' });
    }

    if (errors.length > 0) {
      return HttpResponse.json(
        { status: 400, error: 'Bad Request', message: 'Validation failed', errors },
        { status: 400 }
      );
    }

    // Check duplicate name (case-insensitive excluding current line)
    if (body.name) {
      const lowerName = body.name.trim().toLowerCase();
      const isDuplicate = mockStore.businessLines.some(
        (bl) => bl.id !== id && bl.name.trim().toLowerCase() === lowerName
      );

      if (isDuplicate) {
        return HttpResponse.json(
          {
            status: 409,
            error: 'Conflict',
            message: 'A service with this name already exists',
            errors: [{ field: 'name', message: 'Service name already exists' }],
          },
          { status: 409 }
        );
      }
    }

    // Deal-side clear safeguard:
    // If admin un-ticks "Enable Deal Side" on a line that has accounts with a deal side:
    // show 409 conflict unless confirmClearDealSide: true is passed.
    const willDisableDealSide =
      existing.hasDealSide === true && body.hasDealSide === false;

    if (willDisableDealSide) {
      const affectedAccounts = mockStore.accounts.filter(
        (a) => a.businessLineId === id && a.dealSide !== null && a.dealSide !== undefined
      ).length;

      if (affectedAccounts > 0 && body.confirmClearDealSide !== true) {
        return HttpResponse.json(
          {
            status: 409,
            error: 'Conflict',
            affectedAccounts,
            message: `${affectedAccounts} accounts currently have a deal side. Saving will clear their deal side values.`,
          },
          { status: 409 }
        );
      }

      // If confirmed, clear deal side values from all accounts attached to this line
      if (affectedAccounts > 0 && body.confirmClearDealSide === true) {
        mockStore.accounts.forEach((acc) => {
          if (acc.businessLineId === id) {
            acc.dealSide = null;
          }
        });
      }
    }

    const todayStr = getTodayDateStr();
    const updatedLine: BusinessLineEntity = {
      ...existing,
      name: body.name !== undefined ? body.name.trim() : existing.name,
      description:
        body.description !== undefined
          ? body.description ? body.description.trim() : null
          : existing.description,
      status: body.status !== undefined ? body.status : existing.status,
      hasDealSide: body.hasDealSide !== undefined ? Boolean(body.hasDealSide) : existing.hasDealSide,
      updatedBy: currentUser.id,
      updatedDate: todayStr,
    };

    mockStore.businessLines[index] = updatedLine;
    return HttpResponse.json(updatedLine, { status: 200 });
  }),

  // 6. PATCH /api/business-lines/:id/status (Toggle status)
  http.patch('*/api/business-lines/:id/status', async ({ params }) => {
    await delay(120);
    const currentUser = mockStore.getCurrentMockUser();

    if (currentUser.role !== 'SUPER_ADMIN' && currentUser.role !== 'ADMIN') {
      return HttpResponse.json(
        { status: 403, error: 'Forbidden', message: 'You do not have permission to toggle service status.' },
        { status: 403 }
      );
    }

    const { id } = params;
    const index = mockStore.businessLines.findIndex((b) => b.id === id);

    if (index === -1) {
      return HttpResponse.json(
        { status: 404, error: 'Not Found', message: `Service with id '${id}' not found` },
        { status: 404 }
      );
    }

    const existing = mockStore.businessLines[index];
    const todayStr = getTodayDateStr();
    const newStatus = existing.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';

    const updatedLine: BusinessLineEntity = {
      ...existing,
      status: newStatus,
      updatedBy: currentUser.id,
      updatedDate: todayStr,
    };

    mockStore.businessLines[index] = updatedLine;
    return HttpResponse.json(updatedLine, { status: 200 });
  }),

  // DELETE /api/business-lines/:id (only when inactive and no account or deal uses it)
  http.delete('*/api/business-lines/:id', async ({ params }) => {
    await delay(200);
    const currentUser = mockStore.getCurrentMockUser();
    if (!currentUser.permissions.includes('businessLine.delete')) {
      return HttpResponse.json(
        { status: 403, error: 'Forbidden', message: 'You do not have permission to delete services.' },
        { status: 403 }
      );
    }

    const { id } = params;
    const line = mockStore.businessLines.find((b) => b.id === id);
    if (!line) {
      return HttpResponse.json(
        { status: 404, error: 'Not Found', message: `Service with id '${id}' not found` },
        { status: 404 }
      );
    }
    if (line.usesFaPipeline) {
      return conflictError('id', `${line.name} can't be deleted because the FA Pipeline depends on it.`);
    }
    if (line.status === 'ACTIVE') return stillActiveError(line.name);

    const accounts = mockStore.accounts.filter((a) => a.businessLineId === id).length;
    const deals = pipelineStore.deals.filter((d) => d.businessLineId === id).length;
    if (accounts || deals) {
      const uses = [accounts && countOf(accounts, 'account'), deals && countOf(deals, 'deal')].filter(Boolean).join(' and ');
      return conflictError('id', `${line.name} is used by ${uses}. Keep it inactive, or move those first.`);
    }
    mockStore.businessLines = mockStore.businessLines.filter((b) => b.id !== id);
    return new HttpResponse(null, { status: 204 });
  }),
];

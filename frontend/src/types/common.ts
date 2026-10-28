// Shared list and status shapes for configuration screens.

export type RecordStatus = 'ACTIVE' | 'INACTIVE';

export type SortDirection = 'asc' | 'desc';

export interface SortState {
  field: string;
  direction: SortDirection;
}

// What DataTable shows in its footer (1-based page for display).
export interface PageMeta {
  page: number;
  pageSize: number;
  total: number;
}

// Spring Data page. The backend sends the 0-based index as `number`; the
// mocks send `page`. toPageMeta accepts either.
export interface PageResponse<T> {
  content: T[];
  page?: number;
  number?: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export const toPageMeta = (page: PageResponse<unknown>): PageMeta => ({
  page: (page.page ?? page.number ?? 0) + 1,
  pageSize: page.size,
  total: page.totalElements,
});

export interface Option {
  id: string;
  name: string;
}

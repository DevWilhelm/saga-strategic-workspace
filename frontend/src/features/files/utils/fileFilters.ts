import { addDaysISO, todayISO } from '../../../utils/dates';
import type { FileListParams } from '../../../types/file';

// Filter choices on the Files page and how each maps to GET /api/files params.

const MB = 1024 * 1024;

export const SIZE_FILTERS = [
  { id: 'under-1mb', label: 'Under 1 MB', maxSize: MB },
  { id: '1-10mb', label: '1 – 10 MB', minSize: MB, maxSize: 10 * MB },
  { id: '10-100mb', label: '10 – 100 MB', minSize: 10 * MB, maxSize: 100 * MB },
  { id: 'over-100mb', label: 'Over 100 MB', minSize: 100 * MB },
] as const;
export type SizeFilter = (typeof SIZE_FILTERS)[number]['id'];

export const MODIFIED_FILTERS = [
  { id: '7d', label: 'Last 7 days', days: 7 },
  { id: '30d', label: 'Last 30 days', days: 30 },
  { id: '90d', label: 'Last 90 days', days: 90 },
  { id: '365d', label: 'Last 12 months', days: 365 },
] as const;
export type ModifiedFilter = (typeof MODIFIED_FILTERS)[number]['id'];

// Associated To. A specific account is found through the search box (account
// names are searched), so this only splits linked from unlinked files.
export const ASSOCIATION_FILTERS = [
  { id: 'linked', label: 'Linked to an account' },
  { id: 'not-linked', label: 'Not linked to an account' },
] as const;
export type AssociationFilter = (typeof ASSOCIATION_FILTERS)[number]['id'];

export interface FileFilterValues {
  associatedTo: AssociationFilter | '';
  uploadedBy: string; // '' | user id
  size: SizeFilter | '';
  modified: ModifiedFilter | '';
}

export const EMPTY_FILE_FILTERS: FileFilterValues = { associatedTo: '', uploadedBy: '', size: '', modified: '' };

export const hasFileFilters = (f: FileFilterValues) => Object.values(f).some(Boolean);

export const toFileListParams = (f: FileFilterValues, today = todayISO()): FileListParams => {
  const size = SIZE_FILTERS.find((s) => s.id === f.size);
  const modified = MODIFIED_FILTERS.find((m) => m.id === f.modified);
  return {
    userId: f.uploadedBy || undefined,
    linked: f.associatedTo ? f.associatedTo === 'linked' : undefined,
    minSize: size && 'minSize' in size ? size.minSize : undefined,
    maxSize: size && 'maxSize' in size ? size.maxSize : undefined,
    // "Last 7 days" includes today, so it starts 6 days back.
    modifiedFrom: modified ? addDaysISO(today, -(modified.days - 1)) : undefined,
  };
};

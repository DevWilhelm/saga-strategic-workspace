import { describe, expect, it } from 'vitest';
import { EMPTY_FILE_FILTERS, toFileListParams } from '../utils/fileFilters';

const MB = 1024 * 1024;

describe('file filters', () => {
  it('sends nothing when no filter is chosen', () => {
    expect(Object.values(toFileListParams(EMPTY_FILE_FILTERS)).filter((v) => v !== undefined)).toEqual([]);
  });

  it('maps each choice to the GET /api/files params', () => {
    expect(toFileListParams({ ...EMPTY_FILE_FILTERS, associatedTo: 'linked' })).toMatchObject({ linked: true });
    expect(toFileListParams({ ...EMPTY_FILE_FILTERS, associatedTo: 'not-linked' })).toMatchObject({ linked: false });
    expect(toFileListParams({ ...EMPTY_FILE_FILTERS, uploadedBy: 'usr-1' })).toMatchObject({ userId: 'usr-1' });
    expect(toFileListParams({ ...EMPTY_FILE_FILTERS, size: '1-10mb' })).toMatchObject({ minSize: MB, maxSize: 10 * MB });
    expect(toFileListParams({ ...EMPTY_FILE_FILTERS, size: 'over-100mb' })).toMatchObject({ minSize: 100 * MB, maxSize: undefined });
  });

  it('counts today as the first day of "Last 7 days"', () => {
    expect(toFileListParams({ ...EMPTY_FILE_FILTERS, modified: '7d' }, '2026-11-04').modifiedFrom).toBe('2026-10-29');
  });
});

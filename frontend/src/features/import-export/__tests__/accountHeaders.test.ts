import { describe, expect, it } from 'vitest';
import { ACCOUNT_IMPORT_COLUMNS } from '../constants/accountColumns';
import { analyzeHeaders, matchHeaderToColumn } from '../utils/headerNormalization';

const keyOf = (header: string) => matchHeaderToColumn(header, ACCOUNT_IMPORT_COLUMNS)?.key;

// On screen and in Excel, business lines are "Services" and services are "Industries".
describe('account spreadsheet headers', () => {
  it('reads the template headers into the right fields', () => {
    expect(keyOf('Service*')).toBe('businessLine');
    expect(keyOf('Industry*')).toBe('service');
    expect(keyOf('Category*')).toBe('category');
  });

  it('never loads an Industry column into Category', () => {
    expect(keyOf('Industry')).toBe('service');
    expect(keyOf('industry')).toBe('service');
  });

  it('rejects a file made with the old template instead of mixing up its columns', () => {
    const headers = ACCOUNT_IMPORT_COLUMNS.filter((c) => c.key !== 'service').map((c) => c.header);
    const old = headers.map((h) => (h === 'Service*' ? 'Business line*' : h)).concat('Service*');
    const result = analyzeHeaders(old, ACCOUNT_IMPORT_COLUMNS);
    expect(result.missingRequiredColumns.map((c) => c.key)).toEqual(['service']);
  });
});

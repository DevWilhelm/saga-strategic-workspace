import { accountsApi } from '../../../api/accountsApi';
import { contactsApi } from '../../../api/contactsApi';
import { analyzeHeaders } from './headerNormalization';

/**
 * The contact import used to check company names and duplicates against the first 100
 * accounts and contacts only, so valid rows were rejected as "Unknown company" once the
 * CRM held more. These helpers look up just the names and emails that appear in the file.
 *
 * The list endpoints search by substring across several fields, so an exact name can sit
 * behind many partial matches. Results are therefore read sorted by name, page by page,
 * until the exact name is passed. A backend batch lookup (exact `IN (...)` match) would be
 * cheaper; until one exists this keeps the answer correct.
 */

const CONCURRENCY = 4;
const PAGE_SIZE = 50;
const MAX_PAGES = 10;

export class ImportLookupError extends Error {
  constructor() {
    super("Couldn't check this file's companies and contacts against the CRM. Please try again.");
    this.name = 'ImportLookupError';
  }
}

/** Runs fn over items with at most `limit` requests in flight. */
async function mapWithLimit<T, R>(items: T[], limit: number, fn: (item: T) => Promise<R>): Promise<R[]> {
  const results: R[] = new Array(items.length);
  let next = 0;
  const worker = async () => {
    while (next < items.length) {
      const index = next++;
      results[index] = await fn(items[index]);
    }
  };
  await Promise.all(Array.from({ length: Math.min(limit, items.length) }, worker));
  return results;
}

/** One retry, then a clear error: a failed lookup must not turn into "Unknown company". */
async function withRetry<T>(call: () => Promise<T>): Promise<T> {
  try {
    return await call();
  } catch {
    try {
      return await call();
    } catch {
      throw new ImportLookupError();
    }
  }
}

const distinct = (values: string[]) => {
  const seen = new Map<string, string>();
  for (const value of values) {
    const trimmed = value.trim();
    if (trimmed && !seen.has(trimmed.toLowerCase())) seen.set(trimmed.toLowerCase(), trimmed);
  }
  return [...seen.values()];
};

const normal = (value: string | null | undefined) => (value ?? '').trim().toLowerCase();

/**
 * Collects every record whose `key` equals `target` (case-insensitive), reading the search
 * results sorted by name. When matching on the name itself it stops once the names pass the
 * target; otherwise it reads until the results run out (capped at MAX_PAGES).
 */
async function collectExact<T extends { name: string }>(
  target: string,
  key: (item: T) => string | null | undefined,
  matchesName: boolean,
  fetchPage: (page: number) => Promise<{ content: T[]; totalPages: number }>
): Promise<T[]> {
  const wanted = normal(target);
  const matches: T[] = [];
  for (let page = 0; page < MAX_PAGES; page++) {
    const result = await withRetry(() => fetchPage(page));
    for (const item of result.content) {
      if (normal(key(item)) === wanted) matches.push(item);
    }
    const last = result.content[result.content.length - 1];
    const passedTarget = matchesName && last && normal(last.name) > wanted;
    if (passedTarget || page + 1 >= result.totalPages || result.content.length === 0) break;
  }
  return matches;
}
const nameKey = (item: { name: string }) => item.name;

type ExistingContact = { id: string; name: string; companyId: string; email?: string | null };

export interface ContactImportReferences {
  accounts: Array<{ id: string; name: string }>;
  existingContacts: Array<{ id: string; name: string; companyId: string; email?: string | null }>;
}

/**
 * Finds the CRM accounts whose names appear in the file's Company column, and the existing
 * contacts that could duplicate a row: the same email, or the same name (checked for every
 * row, since the validator also flags name + company duplicates).
 */
export async function lookupContactImportReferences(
  rawHeaders: string[],
  rawRows: Record<string, string>[]
): Promise<ContactImportReferences> {
  const { CONTACT_COLUMNS } = await import('../constants/contactColumns');
  const analysis = analyzeHeaders(rawHeaders, CONTACT_COLUMNS);
  const headerFor = (key: string) =>
    [...analysis.matchedColumns.entries()].find(([, col]) => col.key === key)?.[0];

  const companyHeader = headerFor('company');
  const emailHeader = headerFor('email');
  const nameHeader = headerFor('name');
  const read = (row: Record<string, string>, header?: string) => (header ? String(row[header] ?? '') : '');

  const companyNames = distinct(rawRows.map((row) => read(row, companyHeader)));
  const emails = distinct(rawRows.map((row) => read(row, emailHeader)));
  const names = distinct(rawRows.map((row) => read(row, nameHeader)));

  const accountMatches = await mapWithLimit(companyNames, CONCURRENCY, (name) =>
    collectExact(name, nameKey, true, (page) => accountsApi.getAccounts({ q: name, size: PAGE_SIZE, page, sort: 'name,asc' }))
  );
  const accounts = new Map<string, { id: string; name: string }>();
  for (const acc of accountMatches.flat()) accounts.set(acc.id, { id: acc.id, name: acc.name });

  const contactSearches: Array<{ term: string; key: (c: ExistingContact) => string | null | undefined; matchesName: boolean }> = [
    ...emails.map((email) => ({ term: email, key: (c: ExistingContact) => c.email, matchesName: false })),
    ...names.map((name) => ({ term: name, key: nameKey, matchesName: true })),
  ];
  const contactMatches = await mapWithLimit(contactSearches, CONCURRENCY, ({ term, key, matchesName }) =>
    collectExact<ExistingContact>(term, key, matchesName, (page) =>
      contactsApi.getContacts({ q: term, size: PAGE_SIZE, page, sort: 'name,asc' })
    )
  );
  const existingContacts = new Map<string, ExistingContact>();
  for (const c of contactMatches.flat()) {
    existingContacts.set(c.id, { id: c.id, name: c.name, companyId: c.companyId, email: c.email });
  }

  return { accounts: [...accounts.values()], existingContacts: [...existingContacts.values()] };
}

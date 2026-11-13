import { accountsApi } from '../../../api/accountsApi';
import { contactsApi } from '../../../api/contactsApi';
import { analyzeHeaders } from './headerNormalization';

/**
 * The contact import used to check company names and duplicates against the first 100
 * accounts and contacts only, so valid rows were rejected as "Unknown company" once the
 * CRM held more. These helpers look up just the names and emails that appear in the file.
 */

const CONCURRENCY = 4;
const PER_TERM_LIMIT = 20;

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

const distinct = (values: string[]) => {
  const seen = new Map<string, string>();
  for (const value of values) {
    const trimmed = value.trim();
    if (trimmed && !seen.has(trimmed.toLowerCase())) seen.set(trimmed.toLowerCase(), trimmed);
  }
  return [...seen.values()];
};

export interface ContactImportReferences {
  accounts: Array<{ id: string; name: string }>;
  existingContacts: Array<{ id: string; name: string; companyId: string; email?: string | null }>;
}

/**
 * Finds the CRM accounts whose names appear in the file's Company column, and the existing
 * contacts that could duplicate a row (same email, or same name for rows without an email).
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
  const namesWithoutEmail = distinct(
    rawRows.filter((row) => !read(row, emailHeader).trim()).map((row) => read(row, nameHeader))
  );

  const accountPages = await mapWithLimit(companyNames, CONCURRENCY, (name) =>
    accountsApi.getAccounts({ q: name, size: PER_TERM_LIMIT, page: 0 })
  );
  const accounts = new Map<string, { id: string; name: string }>();
  companyNames.forEach((name, i) => {
    for (const acc of accountPages[i]?.content ?? []) {
      if (acc.name.trim().toLowerCase() === name.toLowerCase()) accounts.set(acc.id, { id: acc.id, name: acc.name });
    }
  });

  const contactTerms = [...emails, ...namesWithoutEmail];
  const contactPages = await mapWithLimit(contactTerms, CONCURRENCY, (term) =>
    contactsApi.getContacts({ q: term, size: PER_TERM_LIMIT, page: 0 })
  );
  const existingContacts = new Map<string, ContactImportReferences['existingContacts'][number]>();
  for (const page of contactPages) {
    for (const c of page?.content ?? []) {
      existingContacts.set(c.id, { id: c.id, name: c.name, companyId: c.companyId, email: c.email });
    }
  }

  return { accounts: [...accounts.values()], existingContacts: [...existingContacts.values()] };
}

import React, { useState } from 'react';
import { ArrowDown, ArrowUp, FileSpreadsheet, SlidersHorizontal, Upload } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { NoAccessPage } from '../../../components/common/NoAccessPage';
import { getApiErrorInfo } from '../../../api/errors';
import { workApi } from '../../../api/workApi';
import { useAuth } from '../../../context/AuthContext';
import type { CallMember, ImportPreview, ImportResult } from '../../../types/work';
import { useCallMembers, useSaveCallMembers, useWorkPeople } from '../hooks/useWork';
import { dayLabel } from '../utils/workFormat';

/** Work Plan Settings (Super Admins): daily call order (W12) and the one-time tracker import (W17). */
export const WorkSettingsPage: React.FC = () => {
  const { user } = useAuth();
  if (user && user.role !== 'SUPER_ADMIN') return <NoAccessPage />;
  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
          <SlidersHorizontal className="h-5 w-5 text-[var(--btn-primary)]" />
          Work Plan Settings
        </h1>
        <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">Only Super Admins see this page.</p>
      </div>
      <CallOrder />
      <TrackerImport />
    </div>
  );
};

// ---------------------------------------------------------------- call order (W12)

const CallOrder: React.FC = () => {
  const members = useCallMembers(true);
  // Edited copy; null until the first change.
  const [draft, setDraft] = useState<CallMember[] | null>(null);
  const save = useSaveCallMembers();
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const list = draft ?? members.data ?? [];

  const move = (i: number, by: number) => {
    const next = [...list];
    const [m] = next.splice(i, 1);
    next.splice(i + by, 0, m);
    setDraft(next);
    setMessage(null);
  };

  return (
    <section className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4" aria-labelledby="call-order">
      <div>
        <h2 id="call-order" className="text-sm font-semibold text-[var(--text)]">Daily call order</h2>
        <p className="text-xs text-[var(--text-secondary)]">
          The order people appear in the Daily Call and the week grid. Untick people who aren't in the call. New users join at the end.
        </p>
      </div>
      {members.isError && <p role="alert" className="text-sm text-[var(--status-overdue-text)]">{getApiErrorInfo(members.error).message}</p>}
      <ol className="divide-y divide-[var(--border)] rounded-lg border border-[var(--border)]">
        {list.map((m, i) => (
          <li key={m.userId} className="flex items-center gap-3 px-3 py-2 text-sm">
            <span className="w-6 text-right text-xs tabular-nums text-[var(--text-secondary)]">{i + 1}</span>
            <label className="flex flex-1 items-center gap-2 text-[var(--text)]">
              <input
                type="checkbox"
                checked={m.included}
                onChange={(e) => {
                  setDraft(list.map((x) => (x.userId === m.userId ? { ...x, included: e.target.checked } : x)));
                  setMessage(null);
                }}
              />
              <span className={m.included ? '' : 'text-[var(--text-secondary)] line-through'}>{m.name}</span>
              {!m.crmAccess && <span className="text-[11px] text-[var(--text-secondary)]">(leave-only)</span>}
            </label>
            <button type="button" aria-label={`Move ${m.name} up`} disabled={i === 0} onClick={() => move(i, -1)}
              className="rounded p-1 text-[var(--text-secondary)] hover:bg-[var(--background)] disabled:opacity-30">
              <ArrowUp className="h-4 w-4" />
            </button>
            <button type="button" aria-label={`Move ${m.name} down`} disabled={i === list.length - 1} onClick={() => move(i, 1)}
              className="rounded p-1 text-[var(--text-secondary)] hover:bg-[var(--background)] disabled:opacity-30">
              <ArrowDown className="h-4 w-4" />
            </button>
          </li>
        ))}
      </ol>
      <div className="flex items-center gap-3">
        <Button
          disabled={!draft}
          loading={save.isPending}
          onClick={() =>
            save.mutate(list.map((m) => ({ userId: m.userId, included: m.included })), {
              onSuccess: () => {
                setDraft(null);
                setMessage({ ok: true, text: 'Call order saved.' });
              },
              onError: (err) => setMessage({ ok: false, text: getApiErrorInfo(err).message }),
            })
          }
        >
          Save order
        </Button>
        {draft && <Button variant="secondary" onClick={() => setDraft(null)}>Undo changes</Button>}
        {message && (
          <p role="status" className={`text-sm ${message.ok ? 'text-[var(--status-success-text)]' : 'text-[var(--status-overdue-text)]'}`}>
            {message.text}
          </p>
        )}
      </div>
    </section>
  );
};

// ---------------------------------------------------------------- tracker import (W17)

const TrackerImport: React.FC = () => {
  const people = useWorkPeople();
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<ImportPreview | null>(null);
  const [mapping, setMapping] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<ImportResult | null>(null);

  const choose = async (f: File | null) => {
    setFile(f);
    setPreview(null);
    setResult(null);
    setError(null);
    if (!f) return;
    setBusy(true);
    try {
      const p = await workApi.importPreview(f);
      setPreview(p);
      setMapping(Object.fromEntries(p.people.filter((x) => x.suggestedUserId).map((x) => [x.name, x.suggestedUserId!])));
    } catch (err) {
      setError(getApiErrorInfo(err).message);
    } finally {
      setBusy(false);
    }
  };

  const run = async () => {
    if (!file) return;
    setBusy(true);
    setError(null);
    try {
      setResult(await workApi.importRun(file, Object.fromEntries(Object.entries(mapping).filter(([, v]) => v))));
    } catch (err) {
      setError(getApiErrorInfo(err).message);
    } finally {
      setBusy(false);
    }
  };

  const mapped = Object.values(mapping).filter(Boolean).length;

  return (
    <section className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4" aria-labelledby="tracker-import">
      <div>
        <h2 id="tracker-import" className="flex items-center gap-2 text-sm font-semibold text-[var(--text)]">
          <FileSpreadsheet className="h-4 w-4 text-[var(--btn-primary)]" /> Import the Excel tracker
        </h2>
        <p className="text-xs text-[var(--text-secondary)]">
          One-time import of the old daily-call workbook (one sheet per month, names in column A, a "Completed Tasks" and "Current
          and Upcoming Tasks" pair per day). Check who each name belongs to before importing. Days someone has already written in the
          system are skipped, so running it twice adds nothing twice. Keep the Excel file as the archive.
        </p>
      </div>
      <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-[var(--btn-secondary-border)] bg-[var(--btn-secondary-bg)] px-4 py-2 text-sm font-semibold text-[var(--btn-secondary-text)]">
        <Upload className="h-4 w-4" />
        {file ? file.name : 'Choose the .xlsx file'}
        <input type="file" accept=".xlsx" className="sr-only" aria-label="Tracker file" disabled={busy}
          onChange={(e) => choose(e.target.files?.[0] ?? null)} />
      </label>
      {busy && <p className="text-sm text-[var(--text-secondary)]">Reading…</p>}
      {error && <p role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2 text-sm text-[var(--status-overdue-text)]">{error}</p>}
      {preview && !result && (
        <div className="space-y-3">
          <p className="text-sm text-[var(--text)]">
            {preview.sheets.length} sheets ({preview.sheets.join(', ')}), {preview.days} days
            {preview.from && preview.to && ` from ${dayLabel(preview.from)} to ${dayLabel(preview.to)}`}, {preview.cells} filled cells.
          </p>
          <div className="overflow-x-auto rounded-lg border border-[var(--border)]">
            <table className="min-w-full text-sm">
              <caption className="sr-only">Names in the tracker</caption>
              <thead className="bg-[var(--table-header-bg)] text-left text-xs text-[var(--text-secondary)]">
                <tr>
                  <th className="px-3 py-2 font-semibold">Name in the tracker</th>
                  <th className="px-3 py-2 font-semibold">Cells</th>
                  <th className="px-3 py-2 font-semibold">User in the system</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border)]">
                {preview.people.map((p) => (
                  <tr key={p.name}>
                    <td className="px-3 py-2 text-[var(--text)]">{p.name}</td>
                    <td className="px-3 py-2 tabular-nums text-[var(--text-secondary)]">{p.cells}</td>
                    <td className="px-3 py-2">
                      <select aria-label={`User for ${p.name}`} value={mapping[p.name] ?? ''}
                        onChange={(e) => setMapping({ ...mapping, [p.name]: e.target.value })}
                        className="h-8 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2 text-sm text-[var(--text)]">
                        <option value="">Don't import</option>
                        {(people.data ?? []).map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
                      </select>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Button icon={Upload} loading={busy} disabled={mapped === 0} onClick={run}>
            Import for {mapped} {mapped === 1 ? 'person' : 'people'}
          </Button>
        </div>
      )}
      {result && (
        <p role="status" className="rounded-lg bg-[var(--status-success-bg)] px-3 py-2 text-sm text-[var(--status-success-text)]">
          Imported {result.updatesCreated} daily updates ({result.lines} lines). Skipped {result.skippedExisting} days already written
          and {result.skippedUnmapped} cells for names you chose not to import.
        </p>
      )}
    </section>
  );
};

import React, { useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, Download, Search, Users } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { getApiErrorInfo } from '../../../api/errors';
import { workApi } from '../../../api/workApi';
import { downloadBlob } from '../../import-export/utils/downloadHelper';
import { addDaysISO, todayISO } from '../../../utils/dates';
import type { GridCell, UpdateLine } from '../../../types/work';
import { useDailyCall, useGrid, useLineSearch, useWorkPeople, useWorkProjects } from '../hooks/useWork';
import { UpdateView } from '../components/UpdateView';
import { ProjectChip } from '../components/WorkBadges';
import { CALL_STATUS_LABEL, CALL_STATUS_STYLE, dayLabel, leaveLabel, mondayOf } from '../utils/workFormat';

type View = 'day' | 'week' | 'search';

/** Daily Call (SPEC.md, 12.2 W11): the whole team's updates for a day, a week grid, and search. */
export const DailyCallPage: React.FC = () => {
  const [view, setView] = useState<View>('day');
  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <Users className="h-5 w-5 text-[var(--btn-primary)]" />
            Daily Call
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Everyone's updates, in call order. Leave comes from the Leave module.
          </p>
        </div>
        <div role="tablist" aria-label="View" className="inline-flex shrink-0 rounded-lg border border-[var(--border)] bg-[var(--surface)] p-0.5">
          {(
            [
              ['day', 'Day'],
              ['week', 'Week grid'],
              ['search', 'Search'],
            ] as const
          ).map(([v, label]) => (
            <button
              key={v}
              type="button"
              role="tab"
              aria-selected={view === v}
              onClick={() => setView(v)}
              className={`rounded-md px-3 py-1.5 text-sm font-medium ${
                view === v ? 'bg-[var(--btn-primary)] text-[var(--btn-primary-text)]' : 'text-[var(--text)] hover:bg-[var(--background)]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>
      {view === 'day' && <DayView />}
      {view === 'week' && <WeekView />}
      {view === 'search' && <SearchView />}
    </div>
  );
};

// ---------------------------------------------------------------- one day

const DayView: React.FC = () => {
  const [date, setDate] = useState<string | undefined>(undefined);
  const call = useDailyCall(date);
  const data = call.data;
  const counts = { UPDATED: 0, NOT_UPDATED: 0, ON_LEAVE: 0 };
  data?.people.forEach((p) => counts[p.status]++);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2">
        <Button variant="secondary" icon={ChevronLeft} aria-label="Previous working day" disabled={!data?.previousWorkingDay}
          onClick={() => data?.previousWorkingDay && setDate(data.previousWorkingDay)} />
        <input
          type="date"
          aria-label="Date"
          value={data?.date ?? ''}
          onChange={(e) => e.target.value && setDate(e.target.value)}
          className="h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 text-sm text-[var(--text)]"
        />
        <Button variant="secondary" icon={ChevronRight} aria-label="Next working day" disabled={!data?.nextWorkingDay}
          onClick={() => data?.nextWorkingDay && setDate(data.nextWorkingDay)} />
        <Button variant="secondary" onClick={() => setDate(undefined)}>
          Today
        </Button>
        {data && (
          <p className="text-sm text-[var(--text-secondary)] sm:ml-2">
            <span className="font-semibold text-[var(--text)]">{dayLabel(data.date)}</span>
            {!data.workingDay && ` · ${data.holidayName ? `Public holiday: ${data.holidayName}` : 'Weekend'}`} · {counts.UPDATED} updated ·{' '}
            {counts.NOT_UPDATED} not yet · {counts.ON_LEAVE} on leave
          </p>
        )}
      </div>
      {call.isError && (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {getApiErrorInfo(call.error).message}
        </div>
      )}
      {call.isLoading && <p className="text-sm text-[var(--text-secondary)]">Loading…</p>}
      <ol className="space-y-3">
        {data?.people.map((p) => (
          <li key={p.person.id} className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4">
            <div className="mb-2 flex flex-wrap items-center gap-2">
              <h2 className="text-sm font-bold text-[var(--text)]">{p.person.name}</h2>
              <span className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${CALL_STATUS_STYLE[p.status]}`}>
                {CALL_STATUS_LABEL[p.status]}
              </span>
              {p.leave && <span className="text-xs text-[var(--status-info-text)]">{leaveLabel(p.leave)}</span>}
            </div>
            {p.update ? (
              <UpdateView update={p.update} />
            ) : (
              <p className="text-sm text-[var(--text-secondary)]">{p.status === 'ON_LEAVE' ? 'No update needed.' : 'No update yet.'}</p>
            )}
          </li>
        ))}
      </ol>
      {data && data.people.length === 0 && (
        <p className="text-sm text-[var(--text-secondary)]">Nobody is in the daily call. A Super Admin can add people in Work Plan Settings.</p>
      )}
    </div>
  );
};

// ---------------------------------------------------------------- week grid (W11, W18)

const CellLines: React.FC<{ lines: UpdateLine[] }> = ({ lines }) => (
  <ul className="space-y-0.5">
    {lines.map((l) => (
      <li key={l.id} className="flex items-start gap-1">
        <ProjectChip project={l.project} />
        <span className="break-words">{l.text}</span>
      </li>
    ))}
  </ul>
);

const WeekView: React.FC = () => {
  const [from, setFrom] = useState(() => mondayOf(todayISO()));
  const [to, setTo] = useState(() => addDaysISO(mondayOf(todayISO()), 4));
  const valid = !!from && !!to && from <= to;
  const grid = useGrid(from, to, valid);
  const [exporting, setExporting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const shiftWeek = (days: number) => {
    const monday = addDaysISO(mondayOf(from), days);
    setFrom(monday);
    setTo(addDaysISO(monday, 4));
  };

  const exportExcel = async () => {
    setExporting(true);
    setError(null);
    try {
      downloadBlob(await workApi.exportGrid(from, to), `work-plan-${from}-to-${to}.xlsx`);
    } catch (err) {
      setError(getApiErrorInfo(err).message);
    } finally {
      setExporting(false);
    }
  };

  const cellOf = (cells: GridCell[], date: string) => cells.find((c) => c.date === date);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2">
        <Button variant="secondary" icon={ChevronLeft} aria-label="Previous week" onClick={() => shiftWeek(-7)} />
        <label className="flex items-center gap-1.5 text-sm text-[var(--text)]">
          From
          <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} aria-label="From"
            className="h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2 text-sm" />
        </label>
        <label className="flex items-center gap-1.5 text-sm text-[var(--text)]">
          To
          <input type="date" value={to} onChange={(e) => setTo(e.target.value)} aria-label="To"
            className="h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2 text-sm" />
        </label>
        <Button variant="secondary" icon={ChevronRight} aria-label="Next week" onClick={() => shiftWeek(7)} />
        <Button icon={Download} loading={exporting} disabled={!valid} onClick={exportExcel} className="sm:ml-auto">
          Export to Excel
        </Button>
      </div>
      {(error || grid.isError) && (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {error ?? getApiErrorInfo(grid.error).message}
        </div>
      )}
      {grid.data && (
        <div className="overflow-x-auto rounded-xl border border-[var(--border)] bg-[var(--surface)]">
          <table className="min-w-full border-collapse text-xs">
            <caption className="sr-only">Week grid</caption>
            <thead>
              <tr className="bg-[var(--table-header-bg)]">
                <th rowSpan={2} className="sticky left-0 z-10 min-w-32 border-b border-r border-[var(--border)] bg-[var(--table-header-bg)] px-3 py-2 text-left font-semibold text-[var(--text)]">
                  Team member
                </th>
                {grid.data.days.map((d) => (
                  <th key={d.date} colSpan={2} className="border-b border-r border-[var(--border)] px-3 py-2 text-center font-semibold text-[var(--text)]">
                    {dayLabel(d.date)}
                    {d.holidayName && <span className="block font-normal text-[var(--text-secondary)]">{d.holidayName}</span>}
                  </th>
                ))}
              </tr>
              <tr className="bg-[var(--table-header-bg)]">
                {grid.data.days.map((d) => (
                  <React.Fragment key={d.date}>
                    <th className="min-w-48 border-b border-r border-[var(--border)] px-2 py-1 font-medium text-[var(--text-secondary)]">Done</th>
                    <th className="min-w-48 border-b border-r border-[var(--border)] px-2 py-1 font-medium text-[var(--text-secondary)]">Today & next</th>
                  </React.Fragment>
                ))}
              </tr>
            </thead>
            <tbody>
              {grid.data.rows.map((r) => (
                <tr key={r.person.id} className="align-top">
                  <th scope="row" className="sticky left-0 z-10 border-b border-r border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-left font-semibold text-[var(--text)]">
                    {r.person.name}
                  </th>
                  {grid.data!.days.map((d) => {
                    const c = cellOf(r.cells, d.date);
                    return (
                      <React.Fragment key={d.date}>
                        <td className="border-b border-r border-[var(--border)] px-2 py-1.5 text-[var(--text)]">
                          {c?.leave && <p className="mb-1 font-semibold text-[var(--status-info-text)]">{leaveLabel(c.leave)}</p>}
                          {c && <CellLines lines={c.done} />}
                        </td>
                        <td className="border-b border-r border-[var(--border)] px-2 py-1.5 text-[var(--text)]">
                          {c && <CellLines lines={c.next} />}
                          {c?.blockers && <p className="mt-1 text-[var(--status-warning-text)]">Blockers: {c.blockers}</p>}
                        </td>
                      </React.Fragment>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

// ---------------------------------------------------------------- search (W15)

const SearchView: React.FC = () => {
  const people = useWorkPeople();
  const projects = useWorkProjects();
  const [text, setText] = useState('');
  const [q, setQ] = useState('');
  const [userId, setUserId] = useState('');
  const [projectId, setProjectId] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [page, setPage] = useState(0);
  const any = !!(q || userId || projectId || from || to);
  const results = useLineSearch(
    { q, userId: userId || undefined, projectId: projectId || undefined, from: from || undefined, to: to || undefined, page, size: 30 },
    any
  );

  useEffect(() => {
    const timer = setTimeout(() => {
      setQ(text);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [text]);

  const select = 'h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2 text-sm text-[var(--text)]';
  return (
    <div className="space-y-4">
      <div className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-[var(--text-secondary)]" />
          <input type="search" value={text} onChange={(e) => setText(e.target.value)} aria-label="Search updates"
            placeholder="Search what people wrote, or a name"
            className="w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] py-2 pl-9 pr-3 text-sm text-[var(--text)]" />
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select aria-label="Person" value={userId} onChange={(e) => { setUserId(e.target.value); setPage(0); }} className={select}>
            <option value="">Everyone</option>
            {(people.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
          <select aria-label="Project" value={projectId} onChange={(e) => { setProjectId(e.target.value); setPage(0); }} className={select}>
            <option value="">All projects</option>
            {(projects.data ?? []).map((p) => <option key={p.id} value={p.id}>{`${p.code} · ${p.name}`}</option>)}
          </select>
          <input type="date" aria-label="From" value={from} onChange={(e) => { setFrom(e.target.value); setPage(0); }} className={select} />
          <input type="date" aria-label="To" value={to} onChange={(e) => { setTo(e.target.value); setPage(0); }} className={select} />
        </div>
      </div>
      {!any && <p className="text-sm text-[var(--text-secondary)]">Type a word, or choose a person, project or dates.</p>}
      {results.data && (
        <>
          <p className="text-xs text-[var(--text-secondary)]">{results.data.totalElements} lines found</p>
          <ul className="divide-y divide-[var(--border)] rounded-xl border border-[var(--border)] bg-[var(--surface)]">
            {results.data.content.map((l) => (
              <li key={l.id} className="flex flex-col gap-1 px-4 py-2.5 sm:flex-row sm:items-start sm:gap-3">
                <span className="w-44 shrink-0 text-xs text-[var(--text-secondary)]">
                  {dayLabel(l.date)}
                  <span className="block font-semibold text-[var(--text)]">{l.person.name}</span>
                </span>
                <span className="w-16 shrink-0 text-[11px] font-semibold uppercase text-[var(--text-secondary)]">
                  {l.kind === 'DONE' ? 'Done' : 'Next'}
                </span>
                <span className="flex min-w-0 items-start gap-1.5 text-sm text-[var(--text)]">
                  <ProjectChip project={l.project} />
                  <span className="break-words">{l.text}</span>
                </span>
              </li>
            ))}
          </ul>
          {results.data.totalPages > 1 && (
            <div className="flex items-center justify-end gap-2 text-sm">
              <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
              <span className="text-[var(--text-secondary)]">Page {page + 1} of {results.data.totalPages}</span>
              <Button variant="secondary" disabled={page + 1 >= results.data.totalPages} onClick={() => setPage(page + 1)}>Next</Button>
            </div>
          )}
        </>
      )}
    </div>
  );
};

import React, { useEffect, useRef, useState } from 'react';
import { AlertCircle, CalendarCheck2, CheckCircle2, ChevronLeft, ChevronRight, CornerDownRight, Loader2, Sun } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { getApiErrorInfo } from '../../../api/errors';
import { addDaysISO } from '../../../utils/dates';
import type { DailyUpdate, DailyUpdateInput, LineInput, MyDay, UpdateLine, WorkProject, WorkTask } from '../../../types/work';
import { useFlushMyDay, useMyDay, useSaveMyDay, useTasks, useWorkProjects } from '../hooks/useWork';
import { LinesEditor } from '../components/LinesEditor';
import { ProjectChip } from '../components/WorkBadges';
import { dayLabel, leaveLabel } from '../utils/workFormat';

const SAVE_DELAY_MS = 1200;
const toInput = (l: UpdateLine): LineInput => ({ text: l.text, projectId: l.project?.id ?? null, taskId: l.taskId });
const same = (a: LineInput, b: LineInput) =>
  (a.taskId && a.taskId === b.taskId) || a.text.trim().toLowerCase() === b.text.trim().toLowerCase();
const nonEmpty = (lines: LineInput[]) => lines.filter((l) => l.text.trim());

/** My Day (SPEC.md, 12.3): my update for one day. */
export const MyDayPage: React.FC = () => {
  const [date, setDate] = useState<string | undefined>(undefined);
  const day = useMyDay(date);
  const projects = useWorkProjects();
  const tasks = useTasks({ mine: true, status: ['TODO', 'IN_PROGRESS', 'BLOCKED'], page: 0, size: 200 });
  const shown = day.data?.date;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <Sun className="h-5 w-5 text-[var(--btn-primary)]" />
            My Day
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            What you did, what's next, and anything blocking you. Everyone sees it in the Daily Call. Saved as you type.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <Button variant="secondary" icon={ChevronLeft} aria-label="Previous day" disabled={!shown} onClick={() => shown && setDate(addDaysISO(shown, -1))} />
          <input
            type="date"
            aria-label="Date"
            value={shown ?? ''}
            onChange={(e) => e.target.value && setDate(e.target.value)}
            className="h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 text-sm text-[var(--text)]"
          />
          <Button variant="secondary" icon={ChevronRight} aria-label="Next day" disabled={!shown} onClick={() => shown && setDate(addDaysISO(shown, 1))} />
          <Button variant="secondary" className="whitespace-nowrap" onClick={() => setDate(undefined)}>
            Today
          </Button>
        </div>
      </div>

      {day.isError && (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {getApiErrorInfo(day.error).message}
        </div>
      )}
      {day.isLoading || !day.data ? (
        !day.isError && <p className="text-sm text-[var(--text-secondary)]">Loading…</p>
      ) : (
        // A new editor per date, filled from that day's saved update.
        <DayEditor
          key={day.data.date}
          day={day.data}
          isToday={date === undefined}
          projects={projects.data ?? []}
          myTasks={tasks.data?.content ?? []}
        />
      )}
    </div>
  );
};

interface DayEditorProps {
  day: MyDay;
  isToday: boolean;
  projects: WorkProject[];
  myTasks: WorkTask[];
}

const DayEditor: React.FC<DayEditorProps> = ({ day, isToday, projects, myTasks }) => {
  const save = useSaveMyDay();
  const flush = useFlushMyDay();
  const [input, setInput] = useState<DailyUpdateInput>(() => ({
    done: day.update?.done.map(toInput) ?? [],
    next: day.update?.next.map(toInput) ?? [],
    blockers: day.update?.blockers ?? '',
  }));
  const [dirty, setDirty] = useState(false);
  const [savedAt, setSavedAt] = useState<Date | null>(null);
  const [error, setError] = useState<string | null>(null);

  const change = (patch: Partial<DailyUpdateInput>) => {
    setInput((i) => ({ ...i, ...patch }));
    setDirty(true);
  };

  // The latest edits, for saving when the editor closes (another date, another page) before the timer fires.
  const pending = useRef({ input, dirty });
  useEffect(() => {
    pending.current = { input, dirty };
  }, [input, dirty]);
  useEffect(() => {
    const date = day.date;
    return () => {
      if (pending.current.dirty) flush(date, pending.current.input);
    };
  }, [day.date, flush]);

  // Save shortly after typing stops. One save at a time: while one is on its way, the next waits, so an older save
  // can never arrive last and overwrite newer lines.
  useEffect(() => {
    if (!dirty || save.isPending) return;
    const timer = setTimeout(() => {
      setDirty(false);
      save.mutate(
        { date: day.date, input },
        {
          onSuccess: () => {
            setError(null);
            setSavedAt(new Date());
          },
          onError: (err) => setError(getApiErrorInfo(err).message),
        }
      );
    }, SAVE_DELAY_MS);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [dirty, input, save.isPending]);

  const taskTitles = Object.fromEntries(myTasks.map((t) => [t.id, t.title]));
  const done = nonEmpty(input.done);
  const next = nonEmpty(input.next);
  const handled = (l: UpdateLine) => [...done, ...next].some((x) => same(x, toInput(l)));
  const doneAlready = (l: UpdateLine) => done.some((x) => same(x, toInput(l)));
  const previous: DailyUpdate | null = day.previous;
  const leftover = previous?.next.filter((l) => !handled(l)) ?? [];
  const pickable = myTasks.filter((t) => ![...done, ...next].some((l) => l.taskId === t.id));
  const empty = !done.length && !next.length && !input.blockers.trim();

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2 text-sm">
        <span className="font-semibold text-[var(--text)]">{dayLabel(day.date)}</span>
        {!day.workingDay && (
          <span className="rounded-full bg-[var(--status-inactive-bg)] px-2 py-0.5 text-xs font-semibold text-[var(--status-inactive-text)]">
            {day.holidayName ? `Public holiday: ${day.holidayName}` : 'Weekend'}
          </span>
        )}
        {day.leave && (
          <span className="rounded-full bg-[var(--status-info-bg)] px-2 py-0.5 text-xs font-semibold text-[var(--status-info-text)]">
            {leaveLabel(day.leave)}
          </span>
        )}
        <span className="ml-auto inline-flex items-center gap-1 text-xs text-[var(--text-secondary)]" role="status">
          {save.isPending || dirty ? (
            <>
              <Loader2 className="h-3.5 w-3.5 animate-spin" /> Saving…
            </>
          ) : error ? null : savedAt ? (
            <>
              <CheckCircle2 className="h-3.5 w-3.5 text-[var(--status-success-text)]" /> Saved
            </>
          ) : null}
        </span>
      </div>

      {error && (
        <div role="alert" className="flex items-start gap-2 rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          {error}
        </div>
      )}
      {isToday && day.workingDay && !day.leave && empty && !day.update && (
        <div className="rounded-lg bg-[var(--status-warning-bg)] px-3 py-2.5 text-sm text-[var(--status-warning-text)]">
          You haven't written today's update yet.
        </div>
      )}

      <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]">
        <section className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4" aria-label="Your previous plan">
          <h2 className="flex items-center gap-2 text-sm font-semibold text-[var(--text)]">
            <CalendarCheck2 className="h-4 w-4 text-[var(--btn-primary)]" />
            {previous ? `Your plan from ${dayLabel(previous.date)}` : 'Your previous plan'}
          </h2>
          {!previous || previous.next.length === 0 ? (
            <p className="text-sm text-[var(--text-secondary)]">Nothing planned before this day.</p>
          ) : (
            <>
              <p className="text-xs text-[var(--text-secondary)]">Tick what you finished; it moves to Done.</p>
              <ul className="space-y-1.5">
                {previous.next.map((l) => (
                  <li key={l.id} className="flex items-start gap-2 text-sm">
                    <input
                      type="checkbox"
                      aria-label={`Done: ${l.text}`}
                      className="mt-1"
                      checked={doneAlready(l)}
                      disabled={doneAlready(l)}
                      onChange={() =>
                        change({
                          done: [...done, toInput(l)],
                          next: next.filter((x) => !same(x, toInput(l))),
                        })
                      }
                    />
                    <ProjectChip project={l.project} />
                    <span className={doneAlready(l) ? 'text-[var(--text-secondary)] line-through' : 'text-[var(--text)]'}>{l.text}</span>
                  </li>
                ))}
              </ul>
              {leftover.length > 0 && (
                <Button
                  variant="secondary"
                  icon={CornerDownRight}
                  onClick={() => change({ next: [...next, ...leftover.map(toInput)] })}
                >
                  Carry over the rest ({leftover.length})
                </Button>
              )}
            </>
          )}
        </section>

        <section className="space-y-5 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4" aria-label="Your update">
          <LinesEditor
            label="Done"
            lines={input.done}
            onChange={(lines) => change({ done: lines })}
            projects={projects}
            taskTitles={taskTitles}
            placeholder="e.g. AB: finished the store operations slides"
          />
          <div className="space-y-2">
            <LinesEditor
              label="Today & next"
              lines={input.next}
              onChange={(lines) => change({ next: lines })}
              projects={projects}
              taskTitles={taskTitles}
              placeholder="e.g. AB: review the label with the client"
            />
            {pickable.length > 0 && (
              <select
                aria-label="Add from my tasks"
                value=""
                onChange={(e) => {
                  const t = myTasks.find((x) => x.id === e.target.value);
                  if (t) change({ next: [...next, { text: t.title, projectId: t.project?.id ?? null, taskId: t.id }] });
                }}
                className="rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1.5 text-xs text-[var(--text)]"
              >
                <option value="">+ Add from my tasks…</option>
                {pickable.map((t) => (
                  <option key={t.id} value={t.id}>
                    {(t.project ? `${t.project.code}: ` : '') + t.title + (t.overdue ? ' (overdue)' : '')}
                  </option>
                ))}
              </select>
            )}
          </div>
          <div>
            <label htmlFor="blockers" className="mb-1.5 block text-sm font-semibold text-[var(--text)]">
              Blockers / need help <span className="font-normal text-[var(--text-secondary)]">(optional)</span>
            </label>
            <textarea
              id="blockers"
              rows={2}
              maxLength={2000}
              value={input.blockers}
              onChange={(e) => change({ blockers: e.target.value })}
              placeholder="e.g. Waiting for the client's data"
              className="w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1.5 text-sm text-[var(--text)] placeholder:text-[var(--text-secondary)] placeholder:opacity-60"
            />
          </div>
          <p className="text-xs text-[var(--text-secondary)]">
            Press Enter for a new line. Start a line with a project code (e.g. "AB:") to tag it. Ticking a task line as done moves
            the task to Done, or to In review if it has a reviewer.
          </p>
        </section>
      </div>
    </div>
  );
};

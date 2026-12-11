import React, { useMemo, useState } from 'react';
import { CalendarRange, ChevronLeft, ChevronRight } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { Skeleton } from '../../../components/common/Skeleton';
import { toISODate } from '../../../utils/dates';
import type { LeaveCalendarEntry, LeaveType } from '../../../types/leave';
import { isWaiting, LEAVE_CALENDAR_STYLE, LEAVE_STATUS_LABEL, LEAVE_TYPE_LABEL, PART_OF_DAY_LABEL } from '../utils/leaveFormat';
import { useLeaveCalendar, usePublicHolidays } from '../hooks/useLeave';

const monthStart = (d: Date) => new Date(d.getFullYear(), d.getMonth(), 1);
const daysIn = (d: Date) => new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();

/**
 * Who is off this month: one row per person, one column per day. Shows type only, never reasons.
 * Super Admins see everyone; Admins their team; Members their teammates and manager.
 */
export const TeamCalendarPage: React.FC = () => {
  const [month, setMonth] = useState(() => monthStart(new Date()));
  const days = useMemo(
    () => Array.from({ length: daysIn(month) }, (_, i) => new Date(month.getFullYear(), month.getMonth(), i + 1)),
    [month]
  );
  const from = toISODate(days[0]);
  const to = toISODate(days[days.length - 1]);
  const calendar = useLeaveCalendar(from, to);
  const holidays = usePublicHolidays(month.getFullYear());

  const holidayByDate = useMemo(
    () => new Map((holidays.data ?? []).map((h) => [h.date, h.name])),
    [holidays.data]
  );
  const people = useMemo(() => {
    const byPerson = new Map<string, { name: string; entries: LeaveCalendarEntry[] }>();
    (calendar.data ?? []).forEach((e) => {
      const row = byPerson.get(e.userId) ?? { name: e.userName, entries: [] };
      row.entries.push(e);
      byPerson.set(e.userId, row);
    });
    return [...byPerson.entries()].sort((a, b) => a[1].name.localeCompare(b[1].name));
  }, [calendar.data]);

  const entryOn = (entries: LeaveCalendarEntry[], iso: string) =>
    entries.find((e) => e.startDate <= iso && e.endDate >= iso);

  const monthLabel = month.toLocaleDateString('en-GB', { month: 'long', year: 'numeric' });
  const shift = (n: number) => setMonth((m) => new Date(m.getFullYear(), m.getMonth() + n, 1));

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <CalendarRange className="h-5 w-5 text-[var(--btn-primary)]" />
            Team Calendar
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Who is off, by type of leave. Faded blocks are still waiting for approval.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <Button variant="secondary" icon={ChevronLeft} onClick={() => shift(-1)} aria-label="Previous month" />
          <span className="min-w-36 text-center text-sm font-semibold text-[var(--text)]" aria-live="polite">
            {monthLabel}
          </span>
          <Button variant="secondary" icon={ChevronRight} onClick={() => shift(1)} aria-label="Next month" />
          <Button variant="secondary" onClick={() => setMonth(monthStart(new Date()))}>
            Today
          </Button>
        </div>
      </div>

      <div className="flex flex-wrap gap-3 text-xs text-[var(--text-secondary)]">
        {(['PERSONAL', 'ANNUAL', 'SICK'] as LeaveType[]).map((t) => (
          <span key={t} className="flex items-center gap-1.5">
            <span className={`inline-block h-3 w-3 rounded-sm ${LEAVE_CALENDAR_STYLE[t]}`} />
            {LEAVE_TYPE_LABEL[t]}
          </span>
        ))}
        <span className="flex items-center gap-1.5">
          <span className="inline-block h-3 w-3 rounded-sm bg-[var(--table-header-bg)]" />
          Weekend or public holiday
        </span>
      </div>

      {calendar.isLoading ? (
        <Skeleton className="h-64 w-full rounded-xl" />
      ) : calendar.isError ? (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          The calendar couldn't be loaded. {calendar.error?.message}
        </div>
      ) : people.length === 0 ? (
        <div className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-8 text-center text-sm text-[var(--text-secondary)]">
          Nobody is off in {monthLabel}.
        </div>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-[var(--border)] bg-[var(--surface)]">
          <table className="min-w-full border-collapse text-xs">
            <caption className="sr-only">Leave in {monthLabel}</caption>
            <thead>
              <tr className="bg-[var(--table-header-bg)] text-[var(--table-header-text)]">
                <th scope="col" className="sticky left-0 z-10 bg-[var(--table-header-bg)] px-3 py-2 text-left font-semibold">
                  Person
                </th>
                {days.map((d) => {
                  const iso = toISODate(d);
                  const holiday = holidayByDate.get(iso);
                  return (
                    <th key={iso} scope="col" title={holiday} className="w-8 px-0.5 py-2 text-center font-medium">
                      <span className="block text-[10px] opacity-70">{d.toLocaleDateString('en-GB', { weekday: 'narrow' })}</span>
                      {d.getDate()}
                    </th>
                  );
                })}
              </tr>
            </thead>
            <tbody>
              {people.map(([userId, row]) => (
                <tr key={userId} className="border-t border-[var(--border)]">
                  <th scope="row" className="sticky left-0 z-10 whitespace-nowrap bg-[var(--surface)] px-3 py-2 text-left font-medium text-[var(--text)]">
                    {row.name}
                  </th>
                  {days.map((d) => {
                    const iso = toISODate(d);
                    const offDay = d.getDay() === 0 || d.getDay() === 6 || holidayByDate.has(iso);
                    const entry = offDay ? undefined : entryOn(row.entries, iso);
                    const pending = !!entry && isWaiting(entry.status);
                    const label = entry
                      ? `${row.name}: ${LEAVE_TYPE_LABEL[entry.leaveType]}${entry.partOfDay !== 'FULL' ? `, ${PART_OF_DAY_LABEL[entry.partOfDay].toLowerCase()}` : ''} (${LEAVE_STATUS_LABEL[entry.status].toLowerCase()})`
                      : undefined;
                    return (
                      <td key={iso} className={`h-8 p-0.5 text-center ${offDay ? 'bg-[var(--table-header-bg)]' : ''}`}>
                        {entry && (
                          <span
                            title={label}
                            aria-label={label}
                            className={`flex h-6 items-center justify-center rounded-sm text-[10px] font-bold ${LEAVE_CALENDAR_STYLE[entry.leaveType]} ${pending ? 'opacity-50 outline-1 outline-dashed' : ''}`}
                          >
                            {entry.partOfDay !== 'FULL' ? '½' : ''}
                          </span>
                        )}
                      </td>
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

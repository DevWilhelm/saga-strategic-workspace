import React from 'react';
import { AlertTriangle, ListChecks } from 'lucide-react';
import type { DailyUpdate, UpdateLine } from '../../../types/work';
import { ProjectChip } from './WorkBadges';

const Lines: React.FC<{ title: string; lines: UpdateLine[] }> = ({ title, lines }) => (
  <div>
    <p className="text-[11px] font-semibold uppercase tracking-wide text-[var(--text-secondary)]">{title}</p>
    {lines.length === 0 ? (
      <p className="mt-1 text-xs text-[var(--text-secondary)]">—</p>
    ) : (
      <ul className="mt-1 space-y-1">
        {lines.map((l) => (
          <li key={l.id} className="flex items-start gap-1.5 text-sm text-[var(--text)]">
            <span className="mt-1.5 h-1 w-1 shrink-0 rounded-full bg-[var(--text-secondary)]" />
            <ProjectChip project={l.project} />
            <span className="min-w-0 break-words">{l.text}</span>
            {l.taskId && (
              <span title={`Task: ${l.taskTitle ?? ''}`} className="mt-0.5 shrink-0 text-[var(--btn-primary)]">
                <ListChecks className="h-3.5 w-3.5" />
              </span>
            )}
          </li>
        ))}
      </ul>
    )}
  </div>
);

/** A daily update, read only: Done, Today & next and Blockers. */
export const UpdateView: React.FC<{ update: DailyUpdate; compact?: boolean }> = ({ update, compact }) => (
  <div className={compact ? 'space-y-2' : 'grid gap-4 sm:grid-cols-2'}>
    <Lines title="Done" lines={update.done} />
    <Lines title="Today & next" lines={update.next} />
    {update.blockers && (
      <div className="flex items-start gap-1.5 rounded-lg bg-[var(--status-warning-bg)] px-2.5 py-1.5 text-sm text-[var(--status-warning-text)] sm:col-span-2">
        <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
        <span>
          <span className="font-semibold">Blockers: </span>
          {update.blockers}
        </span>
      </div>
    )}
    {(update.edited || update.imported) && (
      <p className="text-[11px] text-[var(--text-secondary)] sm:col-span-2">
        {update.imported ? 'From the Excel tracker' : 'Edited later'}
      </p>
    )}
  </div>
);

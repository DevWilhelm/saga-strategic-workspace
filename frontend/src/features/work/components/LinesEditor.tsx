import React, { useRef } from 'react';
import { ListChecks, Plus, X } from 'lucide-react';
import type { LineInput, WorkProject } from '../../../types/work';

interface LinesEditorProps {
  label: string;
  lines: LineInput[];
  onChange: (lines: LineInput[]) => void;
  projects: WorkProject[];
  /** Titles of linked tasks, by id. */
  taskTitles: Record<string, string>;
  placeholder: string;
}

const EMPTY: LineInput = { text: '', projectId: null, taskId: null };

/**
 * A list of short lines: Enter adds a line below, Backspace on an empty line removes it. A line typed as
 * "AB: …" with an open project's code gets that project when the field is left (W4).
 */
export const LinesEditor: React.FC<LinesEditorProps> = ({ label, lines, onChange, projects, taskTitles, placeholder }) => {
  const inputs = useRef<(HTMLInputElement | null)[]>([]);
  const rows = lines.length ? lines : [EMPTY];
  const open = projects.filter((p) => p.status !== 'CLOSED');

  const set = (i: number, patch: Partial<LineInput>) => onChange(rows.map((l, j) => (j === i ? { ...l, ...patch } : l)));
  const focus = (i: number) => setTimeout(() => inputs.current[i]?.focus(), 0);

  const recognise = (i: number) => {
    const l = rows[i];
    if (l.projectId) return;
    const m = /^\s*[-•*]?\s*([^:]{1,60}):\s*(.+)$/.exec(l.text);
    if (!m) return;
    const key = m[1].trim().toLowerCase();
    const p = open.find((x) => x.code.toLowerCase() === key || x.name.toLowerCase() === key);
    if (p) set(i, { projectId: p.id, text: m[2].trim() });
  };

  return (
    <fieldset>
      <legend className="mb-1.5 text-sm font-semibold text-[var(--text)]">{label}</legend>
      <ul className="space-y-1.5">
        {rows.map((l, i) => {
          const project = projects.find((p) => p.id === l.projectId);
          return (
            <li key={i} className="flex items-center gap-1.5">
              <select
                aria-label={`${label} line ${i + 1} project`}
                value={l.projectId ?? ''}
                onChange={(e) => set(i, { projectId: e.target.value || null })}
                className="w-20 shrink-0 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-1.5 py-1.5 text-xs font-semibold text-[var(--text)] sm:w-24"
                title={project?.name ?? 'No project'}
              >
                <option value="">—</option>
                {projects
                  .filter((p) => p.status !== 'CLOSED' || p.id === l.projectId)
                  .map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.code}
                    </option>
                  ))}
              </select>
              <input
                ref={(el) => {
                  inputs.current[i] = el;
                }}
                type="text"
                aria-label={`${label} line ${i + 1}`}
                value={l.text}
                maxLength={1000}
                placeholder={i === 0 ? placeholder : ''}
                onChange={(e) => set(i, { text: e.target.value })}
                onBlur={() => recognise(i)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault();
                    recognise(i);
                    onChange([...rows.slice(0, i + 1), { ...EMPTY }, ...rows.slice(i + 1)]);
                    focus(i + 1);
                  } else if (e.key === 'Backspace' && l.text === '' && rows.length > 1) {
                    e.preventDefault();
                    onChange(rows.filter((_, j) => j !== i));
                    focus(Math.max(0, i - 1));
                  }
                }}
                className="min-w-0 flex-1 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1.5 text-sm text-[var(--text)] placeholder:text-[var(--text-secondary)] placeholder:opacity-60"
              />
              {l.taskId && (
                <span
                  title={`Task: ${taskTitles[l.taskId] ?? ''}`}
                  className="inline-flex shrink-0 items-center gap-1 rounded-md bg-[var(--status-info-bg)] px-1.5 py-1 text-[10px] font-semibold text-[var(--status-info-text)]"
                >
                  <ListChecks className="h-3 w-3" /> Task
                  <button type="button" aria-label={`Unlink the task from line ${i + 1}`} onClick={() => set(i, { taskId: null })}>
                    <X className="h-3 w-3" />
                  </button>
                </span>
              )}
              <button
                type="button"
                aria-label={`Remove ${label} line ${i + 1}`}
                onClick={() => onChange(rows.length > 1 ? rows.filter((_, j) => j !== i) : [{ ...EMPTY }])}
                className="shrink-0 rounded p-1 text-[var(--text-secondary)] hover:bg-[var(--background)]"
              >
                <X className="h-4 w-4" />
              </button>
            </li>
          );
        })}
      </ul>
      <button
        type="button"
        onClick={() => {
          onChange([...rows, { ...EMPTY }]);
          focus(rows.length);
        }}
        className="mt-1.5 inline-flex items-center gap-1 text-xs font-semibold text-[var(--link)] hover:underline"
      >
        <Plus className="h-3.5 w-3.5" /> Add a line
      </button>
    </fieldset>
  );
};

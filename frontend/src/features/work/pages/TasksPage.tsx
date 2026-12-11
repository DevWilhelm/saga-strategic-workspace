import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { AlertCircle, Columns3, ListChecks, ListTodo, Plus, Search } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { getApiErrorInfo } from '../../../api/errors';
import { TASK_STATUSES, type TaskDue, type TaskSearch, type WorkTask, type WorkTaskStatus } from '../../../types/work';
import { useSetTaskStatus, useTasks, useWorkPeople, useWorkProjects } from '../hooks/useWork';
import { TaskDialog } from '../components/TaskDialog';
import { ProjectChip, TaskStatusBadge, UrgentFlag } from '../components/WorkBadges';
import { TASK_STATUS_LABEL, dayLabel } from '../utils/workFormat';

const DRAG_TYPE = 'application/x-work-task';
const OPEN: WorkTaskStatus[] = ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'BLOCKED'];

const Due: React.FC<{ task: WorkTask }> = ({ task }) =>
  task.dueDate ? (
    <span className={task.overdue ? 'font-semibold text-[var(--status-overdue-text)]' : 'text-[var(--text-secondary)]'}>
      {task.overdue ? 'Overdue · ' : ''}
      {dayLabel(task.dueDate)}
    </span>
  ) : (
    <span className="text-[var(--text-secondary)]">No due date</span>
  );

/** Tasks (SPEC.md, 12.2 W7 and W15): a list and a board, for my tasks or everyone's. */
export const TasksPage: React.FC = () => {
  const [params, setParams] = useSearchParams();
  const people = useWorkPeople();
  const projects = useWorkProjects();
  const [scope, setScope] = useState<'mine' | 'all'>('mine');
  const [layout, setLayout] = useState<'list' | 'board'>('list');
  const [text, setText] = useState('');
  const [q, setQ] = useState('');
  const [projectId, setProjectId] = useState(params.get('projectId') ?? '');
  const [assigneeId, setAssigneeId] = useState('');
  const [status, setStatus] = useState<'open' | 'all' | WorkTaskStatus>('open');
  const [due, setDue] = useState<'' | TaskDue>('');
  const [urgent, setUrgent] = useState(false);
  const [page, setPage] = useState(0);
  const [dialog, setDialog] = useState<{ taskId: string | null } | null>(
    params.get('task') ? { taskId: params.get('task') } : null
  );

  useEffect(() => {
    const timer = setTimeout(() => {
      setQ(text);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [text]);

  // The board shows every status as a column; the list follows the status filter.
  const statuses: WorkTaskStatus[] | undefined =
    layout === 'board' ? undefined : status === 'open' ? OPEN : status === 'all' ? undefined : [status];
  const search: TaskSearch = {
    q,
    mine: scope === 'mine',
    assigneeId: scope === 'all' && assigneeId ? assigneeId : undefined,
    projectId: projectId || undefined,
    status: statuses,
    due: due || undefined,
    urgent,
    page: layout === 'board' ? 0 : page,
    size: layout === 'board' ? 300 : 50,
  };
  const tasks = useTasks(search);
  const setTaskStatus = useSetTaskStatus();
  const [moveError, setMoveError] = useState<string | null>(null);

  const closeDialog = () => {
    setDialog(null);
    if (params.get('task')) {
      params.delete('task');
      setParams(params, { replace: true });
    }
  };

  const move = (task: WorkTask, to: WorkTaskStatus) => {
    if (task.status === to) return;
    setMoveError(null);
    setTaskStatus.mutate({ id: task.id, status: to }, { onError: (err) => setMoveError(getApiErrorInfo(err).message) });
  };

  const select = 'h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2 text-sm text-[var(--text)]';
  const rows = tasks.data?.content ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <ListTodo className="h-5 w-5 text-[var(--btn-primary)]" />
            Tasks
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Work with an owner and a due date. Everyone can see every task.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <Button icon={Plus} className="whitespace-nowrap" onClick={() => setDialog({ taskId: null })}>
            New task
          </Button>
        </div>
      </div>

      <div className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4">
        <div className="flex flex-wrap items-center gap-2">
          <div role="tablist" aria-label="Whose tasks" className="inline-flex rounded-lg border border-[var(--border)] p-0.5">
            {(['mine', 'all'] as const).map((s) => (
              <button key={s} type="button" role="tab" aria-selected={scope === s}
                onClick={() => { setScope(s); setPage(0); }}
                className={`rounded-md px-3 py-1 text-sm font-medium ${scope === s ? 'bg-[var(--btn-primary)] text-[var(--btn-primary-text)]' : 'text-[var(--text)]'}`}>
                {s === 'mine' ? 'My tasks' : 'All tasks'}
              </button>
            ))}
          </div>
          <div role="tablist" aria-label="Layout" className="inline-flex rounded-lg border border-[var(--border)] p-0.5">
            {(
              [
                ['list', 'List', ListChecks],
                ['board', 'Board', Columns3],
              ] as const
            ).map(([l, label, Icon]) => (
              <button key={l} type="button" role="tab" aria-selected={layout === l} onClick={() => setLayout(l)}
                className={`inline-flex items-center gap-1 rounded-md px-3 py-1 text-sm font-medium ${layout === l ? 'bg-[var(--btn-primary)] text-[var(--btn-primary-text)]' : 'text-[var(--text)]'}`}>
                <Icon className="h-3.5 w-3.5" /> {label}
              </button>
            ))}
          </div>
          <div className="relative min-w-48 flex-1">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-[var(--text-secondary)]" />
            <input type="search" aria-label="Search tasks" placeholder="Search titles and notes" value={text}
              onChange={(e) => setText(e.target.value)}
              className="h-9 w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] pl-9 pr-3 text-sm text-[var(--text)]" />
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select aria-label="Project" className={select} value={projectId} onChange={(e) => { setProjectId(e.target.value); setPage(0); }}>
            <option value="">All projects</option>
            {(projects.data ?? []).map((p) => <option key={p.id} value={p.id}>{`${p.code} · ${p.name}`}</option>)}
          </select>
          {scope === 'all' && (
            <select aria-label="Assignee" className={select} value={assigneeId} onChange={(e) => { setAssigneeId(e.target.value); setPage(0); }}>
              <option value="">Anyone</option>
              {(people.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
            </select>
          )}
          {layout === 'list' && (
            <select aria-label="Status" className={select} value={status} onChange={(e) => { setStatus(e.target.value as typeof status); setPage(0); }}>
              <option value="open">Not done</option>
              <option value="all">Any status</option>
              {TASK_STATUSES.map((s) => <option key={s} value={s}>{TASK_STATUS_LABEL[s]}</option>)}
            </select>
          )}
          <select aria-label="Due" className={select} value={due} onChange={(e) => { setDue(e.target.value as typeof due); setPage(0); }}>
            <option value="">Any due date</option>
            <option value="overdue">Overdue</option>
            <option value="today">Due today</option>
            <option value="week">Due in 7 days</option>
            <option value="none">No due date</option>
          </select>
          <label className="flex items-center gap-1.5 text-sm text-[var(--text)]">
            <input type="checkbox" checked={urgent} onChange={(e) => { setUrgent(e.target.checked); setPage(0); }} /> Urgent only
          </label>
        </div>
      </div>

      {(tasks.isError || moveError) && (
        <div role="alert" className="flex items-start gap-2 rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          {moveError ?? getApiErrorInfo(tasks.error).message}
        </div>
      )}
      {tasks.isLoading && <p className="text-sm text-[var(--text-secondary)]">Loading…</p>}

      {tasks.data && layout === 'list' && (
        <>
          {rows.length === 0 ? (
            <p className="rounded-xl border border-dashed border-[var(--border)] p-8 text-center text-sm text-[var(--text-secondary)]">
              No tasks match.
            </p>
          ) : (
            <ul className="divide-y divide-[var(--border)] rounded-xl border border-[var(--border)] bg-[var(--surface)]">
              {rows.map((t) => (
                <li key={t.id}>
                  <button type="button" onClick={() => setDialog({ taskId: t.id })}
                    className="flex w-full flex-col gap-1 px-4 py-3 text-left hover:bg-[var(--background)] xl:flex-row xl:items-center xl:gap-3">
                    <span className="flex min-w-0 flex-1 items-center gap-2">
                      <ProjectChip project={t.project} />
                      <span className="truncate text-sm font-semibold text-[var(--text)]">{t.title}</span>
                      {t.urgent && <UrgentFlag />}
                    </span>
                    <span className="shrink-0 text-xs text-[var(--text-secondary)] xl:w-40">
                      {t.assignee.name}
                      {t.reviewer && <span className="block">Review: {t.reviewer.name}</span>}
                    </span>
                    <span className="shrink-0 text-xs xl:w-44"><Due task={t} /></span>
                    <span className="shrink-0 xl:w-24"><TaskStatusBadge status={t.status} /></span>
                  </button>
                </li>
              ))}
            </ul>
          )}
          {tasks.data.totalPages > 1 && (
            <div className="flex items-center justify-end gap-2 text-sm">
              <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
              <span className="text-[var(--text-secondary)]">Page {page + 1} of {tasks.data.totalPages}</span>
              <Button variant="secondary" disabled={page + 1 >= tasks.data.totalPages} onClick={() => setPage(page + 1)}>Next</Button>
            </div>
          )}
        </>
      )}

      {tasks.data && layout === 'board' && (
        <TaskBoard tasks={rows} onOpen={(id) => setDialog({ taskId: id })} onMove={move} />
      )}

      <TaskDialog
        open={!!dialog}
        taskId={dialog?.taskId ?? null}
        defaults={projectId ? { projectId } : undefined}
        onClose={closeDialog}
      />
    </div>
  );
};

const TaskBoard: React.FC<{
  tasks: WorkTask[];
  onOpen: (id: string) => void;
  onMove: (task: WorkTask, to: WorkTaskStatus) => void;
}> = ({ tasks, onOpen, onMove }) => {
  const [target, setTarget] = useState<WorkTaskStatus | null>(null);
  return (
    <div className="flex gap-3 overflow-x-auto pb-2" aria-label="Task board">
      {TASK_STATUSES.map((s) => {
        const column = tasks.filter((t) => t.status === s);
        return (
          <section
            key={s}
            aria-label={TASK_STATUS_LABEL[s]}
            onDragOver={(e) => {
              if (!e.dataTransfer.types.includes(DRAG_TYPE)) return;
              e.preventDefault();
              setTarget(s);
            }}
            onDragLeave={() => setTarget((c) => (c === s ? null : c))}
            onDrop={(e) => {
              e.preventDefault();
              setTarget(null);
              const task = tasks.find((t) => t.id === e.dataTransfer.getData(DRAG_TYPE));
              if (task) onMove(task, s);
            }}
            className={`min-h-40 w-64 shrink-0 rounded-xl border p-2 xl:w-auto xl:min-w-0 xl:flex-1 ${
              target === s ? 'border-[var(--btn-primary)] bg-[var(--tag-bg)]' : 'border-[var(--border)] bg-[var(--table-header-bg)]'
            }`}
          >
            <h2 className="mb-2 flex items-center justify-between px-1 text-xs font-semibold text-[var(--text)]">
              {TASK_STATUS_LABEL[s]} <span className="text-[var(--text-secondary)]">{column.length}</span>
            </h2>
            <ul className="space-y-2">
              {column.map((t) => (
                <li
                  key={t.id}
                  draggable={t.canEdit}
                  onDragStart={(e) => {
                    e.dataTransfer.setData(DRAG_TYPE, t.id);
                    e.dataTransfer.effectAllowed = 'move';
                  }}
                  className={`rounded-lg border border-[var(--border)] bg-[var(--surface)] p-2.5 shadow-xs ${t.canEdit ? 'cursor-grab' : ''}`}
                >
                  <button type="button" onClick={() => onOpen(t.id)} className="w-full space-y-1 text-left">
                    <span className="flex items-start gap-1.5">
                      <ProjectChip project={t.project} />
                      <span className="text-sm font-semibold text-[var(--text)]">{t.title}</span>
                    </span>
                    <span className="block text-xs text-[var(--text-secondary)]">{t.assignee.name}</span>
                    <span className="flex flex-wrap items-center gap-2 text-xs">
                      <Due task={t} />
                      {t.urgent && <UrgentFlag />}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          </section>
        );
      })}
    </div>
  );
};

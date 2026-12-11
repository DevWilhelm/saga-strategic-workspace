import React, { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Pencil, Plus } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { getApiErrorInfo } from '../../../api/errors';
import { useAuth } from '../../../context/AuthContext';
import { TASK_STATUSES } from '../../../types/work';
import { useProjectTimeline, useTasks, useWorkProject } from '../hooks/useWork';
import { ProjectDialog } from '../components/ProjectDialog';
import { TaskDialog } from '../components/TaskDialog';
import { TaskStatusBadge, UrgentFlag } from '../components/WorkBadges';
import { PROJECT_STATUS_LABEL, PROJECT_STATUS_STYLE, TASK_STATUS_LABEL, dayLabel } from '../utils/workFormat';

/** One project (SPEC.md, 12.2 W14): open tasks, counts by status and a timeline of update lines. */
export const ProjectDetailPage: React.FC = () => {
  const { id = '' } = useParams();
  const { user } = useAuth();
  const project = useWorkProject(id);
  const tasks = useTasks({ projectId: id, status: ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'BLOCKED'], page: 0, size: 200 }, !!id);
  const [page, setPage] = useState(0);
  const timeline = useProjectTimeline(id, page);
  const [editing, setEditing] = useState(false);
  const [task, setTask] = useState<{ id: string | null } | null>(null);
  const p = project.data;

  if (project.isError) {
    return (
      <div className="space-y-4">
        <Link to="/work/projects" className="inline-flex items-center gap-1 text-sm text-[var(--link)]"><ArrowLeft className="h-4 w-4" /> Projects</Link>
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {getApiErrorInfo(project.error).message}
        </div>
      </div>
    );
  }
  if (!p) return <p className="text-sm text-[var(--text-secondary)]">Loading…</p>;

  return (
    <div className="space-y-6">
      <Link to="/work/projects" className="inline-flex items-center gap-1 text-sm text-[var(--link)] hover:underline">
        <ArrowLeft className="h-4 w-4" /> Projects
      </Link>
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="rounded-md bg-[var(--tag-bg)] px-1.5 py-0.5 text-xs font-bold text-[var(--tag-text)]">{p.code}</span>
            <span className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${PROJECT_STATUS_STYLE[p.status]}`}>{PROJECT_STATUS_LABEL[p.status]}</span>
          </div>
          <h1 className="mt-1 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">{p.name}</h1>
          <p className="mt-0.5 text-sm text-[var(--text-secondary)]">
            {[p.clientName, p.lead && `Lead: ${p.lead.name}`].filter(Boolean).join(' · ')}
            {p.accountId && user?.crmAccess !== false && (
              <>
                {' · '}
                <Link to={`/accounts/${p.accountId}`} className="text-[var(--link)] hover:underline">{p.accountName ?? 'CRM account'}</Link>
              </>
            )}
          </p>
          {p.description && <p className="mt-2 max-w-3xl whitespace-pre-line text-sm text-[var(--text)]">{p.description}</p>}
        </div>
        <div className="flex shrink-0 gap-2">
          {p.status !== 'CLOSED' && (
            <Button icon={Plus} className="whitespace-nowrap" onClick={() => setTask({ id: null })}>New task</Button>
          )}
          {p.canEdit && <Button variant="secondary" icon={Pencil} onClick={() => setEditing(true)}>Edit</Button>}
        </div>
      </div>

      <dl className="grid grid-cols-2 gap-3 sm:grid-cols-5">
        {TASK_STATUSES.map((s) => (
          <div key={s} className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-3">
            <dt className="text-xs text-[var(--text-secondary)]">{TASK_STATUS_LABEL[s]}</dt>
            <dd className="text-xl font-bold text-[var(--text)]">{p.taskCounts[s] ?? 0}</dd>
          </div>
        ))}
      </dl>

      <div className="grid gap-4 lg:grid-cols-2">
        <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)]" aria-label="Open tasks">
          <h2 className="border-b border-[var(--border)] px-4 py-3 text-sm font-semibold text-[var(--text)]">
            Open tasks {p.overdueTasks > 0 && <span className="text-[var(--status-overdue-text)]">· {p.overdueTasks} overdue</span>}
          </h2>
          {(tasks.data?.content.length ?? 0) === 0 ? (
            <p className="px-4 py-6 text-sm text-[var(--text-secondary)]">No open tasks.</p>
          ) : (
            <ul className="divide-y divide-[var(--border)]">
              {tasks.data!.content.map((t) => (
                <li key={t.id}>
                  <button type="button" onClick={() => setTask({ id: t.id })} className="flex w-full items-center gap-3 px-4 py-2.5 text-left hover:bg-[var(--background)]">
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-sm font-semibold text-[var(--text)]">{t.title}</span>
                      <span className={`text-xs ${t.overdue ? 'font-semibold text-[var(--status-overdue-text)]' : 'text-[var(--text-secondary)]'}`}>
                        {t.assignee.name}{t.dueDate ? ` · due ${dayLabel(t.dueDate)}` : ''}
                      </span>
                    </span>
                    {t.urgent && <UrgentFlag />}
                    <TaskStatusBadge status={t.status} />
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)]" aria-label="Timeline">
          <h2 className="border-b border-[var(--border)] px-4 py-3 text-sm font-semibold text-[var(--text)]">Timeline</h2>
          {(timeline.data?.content.length ?? 0) === 0 ? (
            <p className="px-4 py-6 text-sm text-[var(--text-secondary)]">Nobody has written about this project yet.</p>
          ) : (
            <ul className="divide-y divide-[var(--border)]">
              {timeline.data!.content.map((l) => (
                <li key={l.id} className="px-4 py-2.5 text-sm">
                  <p className="text-xs text-[var(--text-secondary)]">
                    {dayLabel(l.date)} · <span className="font-semibold text-[var(--text)]">{l.person.name}</span> · {l.kind === 'DONE' ? 'Done' : 'Next'}
                  </p>
                  <p className="text-[var(--text)]">{l.text}</p>
                </li>
              ))}
            </ul>
          )}
          {(timeline.data?.totalPages ?? 0) > 1 && (
            <div className="flex items-center justify-end gap-2 border-t border-[var(--border)] px-4 py-2 text-sm">
              <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Newer</Button>
              <Button variant="secondary" disabled={page + 1 >= (timeline.data?.totalPages ?? 0)} onClick={() => setPage(page + 1)}>Older</Button>
            </div>
          )}
        </section>
      </div>

      {editing && <ProjectDialog project={p} onClose={() => setEditing(false)} />}
      <TaskDialog open={!!task} taskId={task?.id ?? null} defaults={{ projectId: p.id }} onClose={() => setTask(null)} />
    </div>
  );
};

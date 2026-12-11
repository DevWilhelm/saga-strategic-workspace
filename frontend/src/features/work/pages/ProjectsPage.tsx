import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { FolderKanban, Plus } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { getApiErrorInfo } from '../../../api/errors';
import { useAuth } from '../../../context/AuthContext';
import type { WorkProjectStatus } from '../../../types/work';
import { useWorkProjects } from '../hooks/useWork';
import { ProjectDialog } from '../components/ProjectDialog';
import { PROJECT_STATUS_LABEL, PROJECT_STATUS_STYLE, dayLabel } from '../utils/workFormat';

/** Projects (SPEC.md, 12.2 W13): the codes people tag their work with. */
export const ProjectsPage: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN' || user?.role === 'SUPER_ADMIN';
  const projects = useWorkProjects();
  const [status, setStatus] = useState<'' | WorkProjectStatus>('');
  const [creating, setCreating] = useState(false);
  const rows = (projects.data ?? []).filter((p) => !status || p.status === status);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <FolderKanban className="h-5 w-5 text-[var(--btn-primary)]" />
            Projects
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            {isAdmin ? 'Add and change projects here.' : 'Admins add and change projects.'} Open one to see its tasks and history.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <select aria-label="Status" value={status} onChange={(e) => setStatus(e.target.value as typeof status)}
            className="h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2 text-sm text-[var(--text)]">
            <option value="">All statuses</option>
            {(Object.keys(PROJECT_STATUS_LABEL) as WorkProjectStatus[]).map((s) => <option key={s} value={s}>{PROJECT_STATUS_LABEL[s]}</option>)}
          </select>
          {isAdmin && (
            <Button icon={Plus} className="whitespace-nowrap" onClick={() => setCreating(true)}>New project</Button>
          )}
        </div>
      </div>
      {projects.isError && (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {getApiErrorInfo(projects.error).message}
        </div>
      )}
      {projects.isLoading && <p className="text-sm text-[var(--text-secondary)]">Loading…</p>}
      {projects.data && rows.length === 0 && (
        <p className="rounded-xl border border-dashed border-[var(--border)] p-8 text-center text-sm text-[var(--text-secondary)]">No projects yet.</p>
      )}
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {rows.map((p) => (
          <Link key={p.id} to={`/work/projects/${p.id}`}
            className="block rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 transition hover:border-[var(--btn-primary)]">
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <span className="rounded-md bg-[var(--tag-bg)] px-1.5 py-0.5 text-[11px] font-bold text-[var(--tag-text)]">{p.code}</span>
                <h2 className="mt-1.5 truncate text-sm font-bold text-[var(--text)]">{p.name}</h2>
                <p className="truncate text-xs text-[var(--text-secondary)]">
                  {[p.clientName, p.lead && `Lead: ${p.lead.name}`].filter(Boolean).join(' · ') || '—'}
                </p>
              </div>
              <span className={`shrink-0 rounded-full px-2 py-0.5 text-[11px] font-semibold ${PROJECT_STATUS_STYLE[p.status]}`}>
                {PROJECT_STATUS_LABEL[p.status]}
              </span>
            </div>
            <p className="mt-3 flex flex-wrap gap-x-3 text-xs text-[var(--text-secondary)]">
              <span>{p.openTasks} open tasks</span>
              {p.overdueTasks > 0 && <span className="font-semibold text-[var(--status-overdue-text)]">{p.overdueTasks} overdue</span>}
              <span>{p.lastActivity ? `Last activity ${dayLabel(p.lastActivity)}` : 'No activity yet'}</span>
            </p>
          </Link>
        ))}
      </div>
      {creating && <ProjectDialog project={null} onClose={() => setCreating(false)} />}
    </div>
  );
};

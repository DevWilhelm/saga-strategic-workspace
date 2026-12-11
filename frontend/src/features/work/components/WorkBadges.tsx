import React from 'react';
import { Flag } from 'lucide-react';
import type { ProjectRef, WorkTaskStatus } from '../../../types/work';
import { TASK_STATUS_LABEL, TASK_STATUS_STYLE } from '../utils/workFormat';

/** A project's short code, with its name on hover. */
export const ProjectChip: React.FC<{ project: ProjectRef | null; onClick?: () => void }> = ({ project, onClick }) => {
  if (!project) return null;
  const cls =
    'inline-flex shrink-0 items-center rounded-md bg-[var(--tag-bg)] px-1.5 py-0.5 text-[10px] font-bold tracking-wide text-[var(--tag-text)]';
  return onClick ? (
    <button type="button" title={project.name} onClick={onClick} className={`${cls} hover:underline`}>
      {project.code}
    </button>
  ) : (
    <span title={project.name} className={cls}>
      {project.code}
    </span>
  );
};

export const TaskStatusBadge: React.FC<{ status: WorkTaskStatus }> = ({ status }) => (
  <span className={`inline-flex shrink-0 rounded-full px-2 py-0.5 text-[11px] font-semibold ${TASK_STATUS_STYLE[status]}`}>
    {TASK_STATUS_LABEL[status]}
  </span>
);

export const UrgentFlag: React.FC = () => (
  <span className="inline-flex items-center gap-0.5 text-[11px] font-semibold text-[var(--status-overdue-text)]">
    <Flag className="h-3 w-3" /> Urgent
  </span>
);

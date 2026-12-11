import type { CallStatus, LeaveNote, WorkProjectStatus, WorkTaskStatus } from '../../../types/work';

export const TASK_STATUS_LABEL: Record<WorkTaskStatus, string> = {
  TODO: 'To do',
  IN_PROGRESS: 'In progress',
  IN_REVIEW: 'In review',
  DONE: 'Done',
  BLOCKED: 'Blocked',
};

/** Badge colours from the theme's status tokens. */
export const TASK_STATUS_STYLE: Record<WorkTaskStatus, string> = {
  TODO: 'bg-[var(--status-inactive-bg)] text-[var(--status-inactive-text)]',
  IN_PROGRESS: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]',
  IN_REVIEW: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]',
  DONE: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]',
  BLOCKED: 'bg-[var(--status-overdue-bg)] text-[var(--status-overdue-text)]',
};

export const PROJECT_STATUS_LABEL: Record<WorkProjectStatus, string> = {
  ACTIVE: 'Active',
  ON_HOLD: 'On hold',
  CLOSED: 'Closed',
};

export const PROJECT_STATUS_STYLE: Record<WorkProjectStatus, string> = {
  ACTIVE: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]',
  ON_HOLD: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]',
  CLOSED: 'bg-[var(--status-inactive-bg)] text-[var(--status-inactive-text)]',
};

export const CALL_STATUS_LABEL: Record<CallStatus, string> = {
  UPDATED: 'Updated',
  NOT_UPDATED: 'Not updated yet',
  ON_LEAVE: 'On leave',
};

export const CALL_STATUS_STYLE: Record<CallStatus, string> = {
  UPDATED: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]',
  NOT_UPDATED: 'bg-[var(--status-inactive-bg)] text-[var(--status-inactive-text)]',
  ON_LEAVE: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]',
};

const LEAVE_TYPE: Record<LeaveNote['type'], string> = {
  PERSONAL: 'Personal Leave',
  ANNUAL: 'Annual Leave',
  SICK: 'Sick Leave',
};

/** "On leave: Annual Leave (morning)". The reason is never shown (W8). */
export const leaveLabel = (l: LeaveNote): string =>
  `On leave: ${LEAVE_TYPE[l.type]}${l.part === 'MORNING' ? ' (morning)' : l.part === 'AFTERNOON' ? ' (afternoon)' : ''}`;

/** "2027-03-03" → "Wed 3 Mar 2027". */
export const dayLabel = (iso: string): string =>
  new Date(`${iso}T00:00:00`).toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });

/** Monday of the week the date is in. */
export const mondayOf = (iso: string): string => {
  const d = new Date(`${iso}T00:00:00`);
  const shift = (d.getDay() + 6) % 7;
  d.setDate(d.getDate() - shift);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

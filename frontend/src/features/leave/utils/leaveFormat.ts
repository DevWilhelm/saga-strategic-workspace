import { formatISODate } from '../../../utils/dates';
import type { LeaveRequest, LeaveStatus, LeaveType, PartOfDay } from '../../../types/leave';

export const LEAVE_TYPE_LABEL: Record<LeaveType, string> = {
  PERSONAL: 'Personal Leave',
  ANNUAL: 'Annual Leave',
  SICK: 'Sick Leave',
};

export const LEAVE_STATUS_LABEL: Record<LeaveStatus, string> = {
  PENDING: 'Waiting for first approval',
  PENDING_FINAL: 'Waiting for final approval',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
  RECORDED: 'Recorded',
};

export const PART_OF_DAY_LABEL: Record<PartOfDay, string> = {
  FULL: 'Full day',
  MORNING: 'Morning',
  AFTERNOON: 'Afternoon',
};

/** 2 → "2 days", 0.5 → "0.5 day", 1 → "1 day". */
export const formatDays = (days: number | null | undefined): string => {
  if (days === null || days === undefined) return '—';
  const n = Number(days);
  const text = Number.isInteger(n) ? String(n) : n.toFixed(1);
  return `${text} ${n === 1 || n === 0.5 ? 'day' : 'days'}`;
};

/** "15 Mar 2027", "15 – 16 Mar 2027", or "15 Mar 2027 (morning)". */
export const formatLeaveDates = (r: Pick<LeaveRequest, 'startDate' | 'endDate' | 'partOfDay'>): string => {
  if (r.startDate === r.endDate) {
    return r.partOfDay === 'FULL'
      ? formatISODate(r.startDate)
      : `${formatISODate(r.startDate)} (${PART_OF_DAY_LABEL[r.partOfDay].toLowerCase()})`;
  }
  return `${formatISODate(r.startDate)} – ${formatISODate(r.endDate)}`;
};

// Colours reuse the app's status tokens, so light and dark themes both work.
export const LEAVE_TYPE_STYLE: Record<LeaveType, string> = {
  PERSONAL: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]',
  ANNUAL: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]',
  SICK: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]',
};

export const LEAVE_STATUS_STYLE: Record<LeaveStatus, string> = {
  PENDING: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]',
  PENDING_FINAL: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]',
  APPROVED: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]',
  RECORDED: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]',
  REJECTED: 'bg-[var(--status-overdue-bg)] text-[var(--status-overdue-text)]',
  CANCELLED: 'bg-[var(--status-inactive-bg)] text-[var(--status-inactive-text)]',
};

// Solid blocks for the Team Calendar, where small cells need strong colour in both themes.
export const LEAVE_CALENDAR_STYLE: Record<LeaveType, string> = {
  PERSONAL: 'bg-[var(--status-info-text)] text-[var(--surface)]',
  ANNUAL: 'bg-[var(--status-success-text)] text-[var(--surface)]',
  SICK: 'bg-[var(--status-warning-text)] text-[var(--surface)]',
};

/** Waiting at either approval step. */
export const isWaiting = (status: LeaveStatus) => status === 'PENDING' || status === 'PENDING_FINAL';

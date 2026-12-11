import React from 'react';
import { CalendarCheck, CalendarHeart, Thermometer } from 'lucide-react';
import type { LeaveBalance, LeaveType } from '../../../types/leave';
import { formatISODate } from '../../../utils/dates';
import { formatDays, LEAVE_TYPE_LABEL } from '../utils/leaveFormat';

const ICONS: Record<LeaveType, React.ComponentType<{ className?: string }>> = {
  PERSONAL: CalendarHeart,
  ANNUAL: CalendarCheck,
  SICK: Thermometer,
};

/** Personal and Annual show days left; Sick shows days taken, since it has no limit. */
export const LeaveBalanceCards: React.FC<{ balance: LeaveBalance }> = ({ balance }) => {
  const isIntern = balance.employmentType === 'INTERN';
  return (
    <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
      {balance.balances.map((b) => {
        const Icon = ICONS[b.leaveType];
        const notAvailable = b.leaveType === 'ANNUAL' && (isIntern || !b.entitlement);
        let detail: string;
        if (b.leaveType === 'SICK') {
          detail = `${formatDays(b.taken)} taken this year`;
        } else if (b.leaveType === 'ANNUAL' && isIntern) {
          detail = "Interns don't get Annual Leave";
        } else if (notAvailable && balance.annualEligibleFrom) {
          detail = `Available from ${formatISODate(balance.annualEligibleFrom)}`;
        } else {
          detail = `${formatDays(b.taken)} taken · ${formatDays(b.pending)} waiting · ${formatDays(b.entitlement)} a year`;
        }
        return (
          <div
            key={b.leaveType}
            className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 shadow-xs"
          >
            <div className="flex items-center gap-2 text-sm font-semibold text-[var(--text)]">
              <Icon className="h-4 w-4 text-[var(--btn-primary)]" />
              {LEAVE_TYPE_LABEL[b.leaveType]}
            </div>
            <p className="mt-2 text-2xl font-bold text-[var(--text)]">
              {b.leaveType === 'SICK' ? formatDays(b.taken) : notAvailable ? '—' : formatDays(b.remaining)}
              {b.leaveType !== 'SICK' && !notAvailable && (
                <span className="ml-1 text-sm font-medium text-[var(--text-secondary)]">left</span>
              )}
            </p>
            <p className="mt-1 text-xs text-[var(--text-secondary)]">{detail}</p>
          </div>
        );
      })}
    </div>
  );
};

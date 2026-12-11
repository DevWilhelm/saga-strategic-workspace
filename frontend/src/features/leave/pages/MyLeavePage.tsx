import React, { useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { CalendarDays, CheckCircle2, Info, Plus } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { Skeleton } from '../../../components/common/Skeleton';
import { getApiErrorInfo } from '../../../api/errors';
import type { LeaveRequest } from '../../../types/leave';
import { formatDays, formatLeaveDates, isWaiting, LEAVE_TYPE_LABEL } from '../utils/leaveFormat';
import { useCancelLeave, useLeaveBalances, useLeaveRequests } from '../hooks/useLeave';
import { LeaveBalanceCards } from '../components/LeaveBalanceCards';
import { LeaveStatusBadge, LeaveTypeBadge } from '../components/LeaveBadges';
import { ApplyLeaveDialog } from '../components/ApplyLeaveDialog';

const THIS_YEAR = new Date().getFullYear();

export const MyLeavePage: React.FC = () => {
  const [year, setYear] = useState(THIS_YEAR);
  const balances = useLeaveBalances(year);
  const requests = useLeaveRequests('mine', undefined, year);
  const cancel = useCancelLeave();
  const [applyOpen, setApplyOpen] = useState(false);
  const [cancelTarget, setCancelTarget] = useState<LeaveRequest | null>(null);
  const location = useLocation();
  // Set when a leave-only user was sent here from a CRM page.
  const [notice, setNotice] = useState<string | null>((location.state as { notice?: string } | null)?.notice ?? null);
  const [pageError, setPageError] = useState<string | null>(null);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 6000);
    return () => clearTimeout(timer);
  }, [notice]);

  const profileComplete = balances.data?.profileComplete ?? true;

  const confirmCancel = () => {
    if (!cancelTarget) return;
    const target = cancelTarget;
    cancel.mutate(target.id, {
      onSuccess: () => {
        setCancelTarget(null);
        setNotice(`${LEAVE_TYPE_LABEL[target.leaveType]} on ${formatLeaveDates(target)} was cancelled.`);
      },
      onError: (error) => {
        setCancelTarget(null);
        setPageError(getApiErrorInfo(error).message);
      },
    });
  };

  const columns: Column<LeaveRequest>[] = [
    { key: 'dates', header: 'Dates', render: (r) => <span className="whitespace-nowrap">{formatLeaveDates(r)}</span> },
    { key: 'type', header: 'Type', render: (r) => <LeaveTypeBadge type={r.leaveType} /> },
    { key: 'days', header: 'Days', align: 'right', render: (r) => formatDays(r.workingDays) },
    { key: 'status', header: 'Status', render: (r) => <LeaveStatusBadge status={r.status} /> },
    {
      key: 'decision',
      header: 'Decision',
      render: (r) => (
        <span className="text-xs text-[var(--text-secondary)]">
          {r.firstApproverName && (
            <span className="block">
              <span className="font-medium text-[var(--text)]">1st: {r.firstApproverName}</span>
              {r.firstDecisionNote ? ` · ${r.firstDecisionNote}` : ''}
            </span>
          )}
          {r.approverName && (
            <span className="block">
              <span className="font-medium text-[var(--text)]">
                {r.status === 'REJECTED' ? 'Rejected by' : r.leaveType === 'SICK' ? '' : 'Final:'} {r.approverName}
              </span>
              {r.decisionNote ? ` · ${r.decisionNote}` : ''}
            </span>
          )}
          {isWaiting(r.status) && <span className="block">Waiting for {r.waitingForName ?? 'an approver'}</span>}
          {!r.firstApproverName && !r.approverName && !isWaiting(r.status) && '—'}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      align: 'right',
      render: (r) =>
        r.canCancel ? (
          <Button variant="secondary" onClick={() => setCancelTarget(r)} aria-label={`Cancel leave on ${formatLeaveDates(r)}`}>
            Cancel
          </Button>
        ) : null,
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <CalendarDays className="h-5 w-5 text-[var(--btn-primary)]" />
            My Leave
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Your balance and requests. Personal and Annual Leave need two approvals; once finally approved, they can't be cancelled. Weekends and public holidays don't count.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <label className="sr-only" htmlFor="leave-year">
            Year
          </label>
          <select
            id="leave-year"
            value={year}
            onChange={(e) => setYear(Number(e.target.value))}
            className="h-9 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 text-sm text-[var(--text)]"
          >
            {[THIS_YEAR + 1, THIS_YEAR, THIS_YEAR - 1].map((y) => (
              <option key={y} value={y}>
                {y}
              </option>
            ))}
          </select>
          <Button className="whitespace-nowrap" icon={Plus} onClick={() => setApplyOpen(true)} disabled={!profileComplete}>
            Apply for leave
          </Button>
        </div>
      </div>

      {notice && (
        <div role="status" className="flex items-center gap-2 rounded-lg bg-[var(--status-success-bg)] px-3 py-2.5 text-sm text-[var(--status-success-text)]">
          <CheckCircle2 className="h-4 w-4" />
          {notice}
        </div>
      )}
      {pageError && (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {pageError}
        </div>
      )}
      {!profileComplete && (
        <div className="flex items-start gap-2 rounded-lg bg-[var(--status-info-bg)] px-3 py-2.5 text-sm text-[var(--status-info-text)]">
          <Info className="mt-0.5 h-4 w-4 shrink-0" />
          Your start date and employment type aren't set yet, so you can't apply for leave. Ask your admin to add them on the Users page.
        </div>
      )}

      {balances.isLoading ? (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          {[0, 1, 2].map((i) => (
            <Skeleton key={i} className="h-28 rounded-xl" />
          ))}
        </div>
      ) : balances.data ? (
        <LeaveBalanceCards balance={balances.data} />
      ) : null}

      <DataTable
        caption={`My leave requests in ${year}`}
        columns={columns}
        rows={requests.data}
        rowKey={(r) => r.id}
        isLoading={requests.isLoading}
        isError={requests.isError}
        error={requests.error}
        onRetry={() => requests.refetch()}
        emptyMessage={`No leave requests in ${year}.`}
      />

      {applyOpen && (
        <ApplyLeaveDialog
          employmentType={balances.data?.employmentType ?? null}
          onClose={() => setApplyOpen(false)}
          onApplied={(message) => {
            setApplyOpen(false);
            setPageError(null);
            setNotice(message);
          }}
        />
      )}
      <ConfirmDialog
        isOpen={!!cancelTarget}
        title="Cancel this leave?"
        message={
          cancelTarget
            ? `${LEAVE_TYPE_LABEL[cancelTarget.leaveType]} on ${formatLeaveDates(cancelTarget)} (${formatDays(cancelTarget.workingDays)}). The days go back to your balance.`
            : ''
        }
        confirmLabel="Cancel leave"
        cancelLabel="Keep it"
        isDestructive
        isLoading={cancel.isPending}
        onConfirm={confirmCancel}
        onClose={() => setCancelTarget(null)}
      />
    </div>
  );
};

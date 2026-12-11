import React, { useEffect, useState } from 'react';
import { CheckCircle2, ClipboardCheck, Info } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { getApiErrorInfo } from '../../../api/errors';
import { formatISODate } from '../../../utils/dates';
import type { LeaveRequest } from '../../../types/leave';
import { formatDays, formatLeaveDates, LEAVE_TYPE_LABEL } from '../utils/leaveFormat';
import { useCancelLeave, useLeaveApproverStatus, useLeaveRequests } from '../hooks/useLeave';
import { LeaveStatusBadge, LeaveTypeBadge } from '../components/LeaveBadges';
import { DecideLeaveDialog } from '../components/DecideLeaveDialog';

type Tab = 'WAITING' | 'ALL';

/**
 * For the two leave approvers (SPEC.md, section 9). The first approver sees requests waiting for first
 * approval; the final approver sees those waiting for final approval, with the first approver's comment.
 */
export const LeaveApprovalsPage: React.FC = () => {
  const [tab, setTab] = useState<Tab>('WAITING');
  const approver = useLeaveApproverStatus();
  const requests = useLeaveRequests('approvals');
  const cancel = useCancelLeave();
  const [decision, setDecision] = useState<{ request: LeaveRequest; decision: 'approve' | 'reject' } | null>(null);
  const [cancelTarget, setCancelTarget] = useState<LeaveRequest | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [pageError, setPageError] = useState<string | null>(null);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 6000);
    return () => clearTimeout(timer);
  }, [notice]);

  const step = approver.data?.approverStep ?? null;
  const waiting = (requests.data ?? []).filter((r) => r.canDecide);
  const rows = tab === 'WAITING' ? waiting : requests.data;

  const columns: Column<LeaveRequest>[] = [
    { key: 'who', header: 'Person', render: (r) => <span className="font-medium text-[var(--text)]">{r.userName}</span> },
    { key: 'type', header: 'Type', render: (r) => <LeaveTypeBadge type={r.leaveType} /> },
    { key: 'dates', header: 'Dates', render: (r) => <span className="whitespace-nowrap">{formatLeaveDates(r)}</span> },
    { key: 'days', header: 'Days', align: 'right', render: (r) => formatDays(r.workingDays) },
    {
      key: 'reason',
      header: 'Reason',
      render: (r) => (
        <span className="text-xs text-[var(--text-secondary)]">
          {r.reason ?? '—'}
          {r.firstApproverName && (
            <span className="mt-1 block">
              <span className="font-medium text-[var(--text)]">First approval: {r.firstApproverName}</span>
              {r.firstDecisionNote ? ` · "${r.firstDecisionNote}"` : ''}
            </span>
          )}
        </span>
      ),
    },
    tab === 'WAITING'
      ? {
          key: 'asked',
          header: 'Asked on',
          render: (r) => <span className="whitespace-nowrap text-xs">{formatISODate(r.createdAt.slice(0, 10))}</span>,
        }
      : { key: 'status', header: 'Status', render: (r) => <LeaveStatusBadge status={r.status} /> },
    {
      key: 'actions',
      header: '',
      align: 'right',
      render: (r) => (
        <div className="flex justify-end gap-2">
          {r.canDecide && (
            <>
              <Button onClick={() => setDecision({ request: r, decision: 'approve' })} aria-label={`Approve ${r.userName}'s leave`}>
                Approve
              </Button>
              <Button variant="secondary" onClick={() => setDecision({ request: r, decision: 'reject' })} aria-label={`Reject ${r.userName}'s leave`}>
                Reject
              </Button>
            </>
          )}
          {!r.canDecide && r.canCancel && (
            <Button variant="secondary" onClick={() => setCancelTarget(r)} aria-label={`Cancel ${r.userName}'s leave`}>
              Cancel
            </Button>
          )}
        </div>
      ),
    },
  ];

  const tabClass = (t: Tab) =>
    `rounded-md px-3 py-1.5 text-sm font-medium ${
      tab === t ? 'bg-[var(--btn-primary)] text-[var(--btn-primary-text)]' : 'text-[var(--text-secondary)] hover:text-[var(--text)]'
    }`;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
          <ClipboardCheck className="h-5 w-5 text-[var(--btn-primary)]" />
          Leave Approvals
        </h1>
        <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
          {step === 'FINAL'
            ? 'You give the final approval for Personal and Annual Leave, after the first approver. Once you approve, only you can cancel it.'
            : step === 'FIRST'
              ? 'You give the first approval for Personal and Annual Leave. Approved requests then go to the final approver.'
              : 'Personal and Annual Leave need two approvals. Sick Leave needs none.'}
        </p>
      </div>

      {approver.data && !step ? (
        <div className="flex items-start gap-2 rounded-lg bg-[var(--status-info-bg)] px-3 py-2.5 text-sm text-[var(--status-info-text)]">
          <Info className="mt-0.5 h-4 w-4 shrink-0" />
          You aren't one of the two leave approvers. A Super Admin chooses them on Leave Settings.
        </div>
      ) : (
        <>
          <div role="tablist" aria-label="Requests" className="inline-flex gap-1 rounded-lg border border-[var(--border)] bg-[var(--surface)] p-1">
            <button role="tab" aria-selected={tab === 'WAITING'} className={tabClass('WAITING')} onClick={() => setTab('WAITING')}>
              Waiting for you{requests.data ? ` (${waiting.length})` : ''}
            </button>
            <button role="tab" aria-selected={tab === 'ALL'} className={tabClass('ALL')} onClick={() => setTab('ALL')}>
              All this year
            </button>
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

          <DataTable
            caption={tab === 'WAITING' ? 'Leave requests waiting for your decision' : 'Leave requests that reached you this year'}
            columns={columns}
            rows={rows}
            rowKey={(r) => r.id}
            isLoading={requests.isLoading}
            isError={requests.isError}
            error={requests.error}
            onRetry={() => requests.refetch()}
            emptyMessage={tab === 'WAITING' ? 'Nothing is waiting for you.' : 'No leave has reached you this year yet.'}
          />
        </>
      )}

      {decision && (
        <DecideLeaveDialog
          request={decision.request}
          decision={decision.decision}
          onClose={() => setDecision(null)}
          onDone={(message) => {
            setDecision(null);
            setPageError(null);
            setNotice(message);
          }}
        />
      )}
      <ConfirmDialog
        isOpen={!!cancelTarget}
        title="Cancel this approved leave?"
        message={
          cancelTarget
            ? `${cancelTarget.userName}'s ${LEAVE_TYPE_LABEL[cancelTarget.leaveType]} on ${formatLeaveDates(cancelTarget)}. The days go back to their balance.`
            : ''
        }
        confirmLabel="Cancel leave"
        cancelLabel="Keep it"
        isDestructive
        isLoading={cancel.isPending}
        onConfirm={() => {
          if (!cancelTarget) return;
          const target = cancelTarget;
          cancel.mutate(target.id, {
            onSuccess: () => {
              setCancelTarget(null);
              setNotice(`Cancelled: ${target.userName}'s ${LEAVE_TYPE_LABEL[target.leaveType]} on ${formatLeaveDates(target)}.`);
            },
            onError: (error) => {
              setCancelTarget(null);
              setPageError(getApiErrorInfo(error).message);
            },
          });
        }}
        onClose={() => setCancelTarget(null)}
      />
    </div>
  );
};

import React, { useState } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import type { LeaveRequest } from '../../../types/leave';
import { formatDays, formatLeaveDates, LEAVE_TYPE_LABEL } from '../utils/leaveFormat';
import { useDecideLeave } from '../hooks/useLeave';

const NOTE_MAX = 1000;

interface DecideLeaveDialogProps {
  request: LeaveRequest;
  decision: 'approve' | 'reject';
  onClose: () => void;
  onDone: (message: string) => void;
}

/** Approve (comment optional) or reject (reason required). */
export const DecideLeaveDialog: React.FC<DecideLeaveDialogProps> = ({ request, decision, onClose, onDone }) => {
  const decide = useDecideLeave();
  const [note, setNote] = useState('');
  const [error, setError] = useState<string | null>(null);
  const approving = decision === 'approve';

  const submit = (event: React.FormEvent) => {
    event.preventDefault();
    if (!approving && !note.trim()) {
      setError('Please give a reason for rejecting.');
      return;
    }
    decide.mutate(
      { id: request.id, decision, note: note.trim() || undefined },
      {
        onSuccess: (saved) => {
          const what = `${request.userName}'s ${LEAVE_TYPE_LABEL[request.leaveType]}`;
          onDone(
            saved.status === 'PENDING_FINAL'
              ? `First approval given: ${what} now goes to ${saved.waitingForName ?? 'the final approver'} for final approval.`
              : saved.status === 'APPROVED'
                ? `Final approval given: ${what} is approved.`
                : `Rejected: ${what}.`
          );
        },
        onError: (e) => setError(getApiErrorInfo(e).message),
      }
    );
  };

  return (
    <Modal
      open
      size="sm"
      title={approving ? 'Approve leave' : 'Reject leave'}
      description={`${request.userName} · ${LEAVE_TYPE_LABEL[request.leaveType]} · ${formatLeaveDates(request)} (${formatDays(request.workingDays)})`}
      onClose={onClose}
      busy={decide.isPending}
    >
      <form onSubmit={submit} noValidate className="space-y-4">
        {request.firstApproverName && (
          <p className="rounded-lg border border-[var(--border)] px-3 py-2 text-sm text-[var(--text)]">
            <span className="font-semibold">First approval: </span>
            {request.firstApproverName}
            {request.firstDecisionNote ? ` · "${request.firstDecisionNote}"` : ''}
          </p>
        )}
        {request.reason && (
          <p className="rounded-lg border border-[var(--border)] px-3 py-2 text-sm text-[var(--text)]">
            <span className="font-semibold">Their reason: </span>
            {request.reason}
          </p>
        )}
        <FieldShell
          label={approving ? 'Comment' : 'Reason for rejecting'}
          required={!approving}
          hint={
            approving
              ? request.status === 'PENDING_FINAL'
                ? 'Optional. After your final approval, they can no longer cancel this leave.'
                : 'Optional. They will see it.'
              : 'They will see it.'
          }
          error={error ?? undefined}
          count={{ value: note.length, max: NOTE_MAX }}
        >
          {({ inputId, describedBy, invalid }) => (
            <textarea
              id={inputId}
              rows={3}
              maxLength={NOTE_MAX}
              value={note}
              onChange={(e) => {
                setNote(e.target.value);
                setError(null);
              }}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>
        {error && !approving && note.trim() && (
          <p role="alert" className="flex items-center gap-2 text-sm text-[var(--status-overdue-text)]">
            <AlertCircle className="h-4 w-4" />
            {error}
          </p>
        )}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={decide.isPending}>
            Cancel
          </Button>
          <Button type="submit" variant={approving ? 'primary' : 'danger'} loading={decide.isPending}>
            {approving ? (request.status === 'PENDING_FINAL' ? 'Give final approval' : 'Approve') : 'Reject'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};

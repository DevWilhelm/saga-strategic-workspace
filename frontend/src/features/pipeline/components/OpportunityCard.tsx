import React from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, CalendarClock, Pencil, Trash2, User as UserIcon } from 'lucide-react';
import { faCommission, formatMoney } from '../utils/pipelineMath';
import { formatISODate, todayISO } from '../../../utils/dates';
import {
  LOST_REASON_LABELS,
  STAGE_LABELS,
  isOpenStage,
  stagesOf,
  type Opportunity,
  type OpportunityStage,
} from '../../../types/opportunity';

interface OpportunityCardProps {
  deal: Opportunity;
  // May edit and move this deal (opportunity.manage on its owner).
  canManage: boolean;
  // May move a Won/Lost deal back to an open stage (Admins).
  canReopen: boolean;
  // May delete this deal: whoever manages it while open, Admins once Won or Lost.
  canDelete: boolean;
  onMove: (deal: Opportunity, stage: OpportunityStage) => void;
  onEdit: (deal: Opportunity) => void;
  onDelete: (deal: Opportunity) => void;
}

export const DRAG_TYPE = 'application/x-crm-opportunity';

// "Fee $100K × 20%", or which part is still missing.
const faPricing = (deal: Opportunity) => {
  const fee = deal.projectFee != null ? `Fee ${formatMoney(deal.projectFee, true)}` : null;
  const share = deal.commissionPercent != null ? `${deal.commissionPercent}%` : null;
  if (fee && share) return `${fee} × ${share}`;
  if (fee) return `${fee} · share not set`;
  if (share) return `Share ${share} · fee not set`;
  return null;
};

export const OpportunityCard: React.FC<OpportunityCardProps> = ({ deal, canManage, canReopen, canDelete, onMove, onEdit, onDelete }) => {
  const open = isOpenStage(deal.stage);
  const canMove = canManage && (open || canReopen);
  const closePassed = open && !!deal.expectedCloseDate && deal.expectedCloseDate < todayISO();
  const isFa = deal.pipeline === 'FA';
  const priced = faCommission(deal.projectFee, deal.commissionPercent) != null;

  return (
    <article
      draggable={canMove}
      onDragStart={(e) => {
        e.dataTransfer.setData(DRAG_TYPE, deal.id);
        e.dataTransfer.effectAllowed = 'move';
      }}
      aria-label={deal.name}
      // relative: keeps the sr-only labels inside the board's scroll area.
      className={`relative rounded-lg border border-[var(--border)] bg-[var(--surface)] p-3 shadow-xs transition ${
        canMove ? 'cursor-grab hover:border-[var(--btn-primary)] active:cursor-grabbing' : ''
      }`}
    >
      <div className="flex items-start justify-between gap-2">
        <h3 className="min-w-0 text-sm leading-snug font-semibold text-[var(--text)]">{deal.name}</h3>
        {deal.isStale && (
          <span
            className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[var(--status-warning-bg)] px-1.5 py-0.5 text-[10px] font-bold text-[var(--status-warning-text)]"
            title={`No stage change for ${deal.daysInStage} days`}
          >
            <AlertTriangle className="h-3 w-3" />
            Stale
          </span>
        )}
      </div>

      <p className="mt-1 text-xs text-[var(--text-secondary)]">
        <Link to={`/accounts/${deal.accountId}`} className="font-medium text-[var(--link)] hover:underline">
          {deal.accountName}
        </Link>
        {' · '}
        <Link to={`/contacts/${deal.contactId}`} className="text-[var(--link)] hover:underline">
          {deal.contactName}
        </Link>
      </p>
      {(!isFa || deal.projectValue != null) && (
        <p className="mt-1.5">
          <span className="inline-block rounded bg-[var(--table-header-bg)] px-1.5 py-0.5 text-[11px] font-medium text-[var(--text)]">
            {isFa ? `Project ${formatMoney(deal.projectValue as number, true)}` : deal.businessLineName}
          </span>
        </p>
      )}

      <div className="mt-2.5 flex items-baseline justify-between gap-2">
        <div className="min-w-0">
          {isFa && !priced ? (
            <p className="text-sm font-semibold text-[var(--text-secondary)]">{open ? 'Not priced yet' : 'No commission'}</p>
          ) : (
            <p className="text-base font-bold text-[var(--text)] tabular-nums">{formatMoney(deal.value)}</p>
          )}
          {isFa && faPricing(deal) && (
            <p className="text-[11px] text-[var(--text-secondary)] tabular-nums">{faPricing(deal)}</p>
          )}
        </div>
        {open && (
          <span className="text-xs font-semibold text-[var(--text-secondary)] tabular-nums" title="Chance of winning">
            {deal.effectiveProbability}%
          </span>
        )}
      </div>

      <dl className="mt-2.5 space-y-1 text-[11px] text-[var(--text-secondary)]">
        <div className="flex items-center gap-1.5">
          <CalendarClock className="h-3.5 w-3.5 shrink-0" />
          <dt className="sr-only">{open ? 'Expected close' : 'Closed'}</dt>
          <dd className={closePassed ? 'font-semibold text-[var(--status-overdue-text)]' : ''}>
            {open
              ? deal.expectedCloseDate
                ? `${closePassed ? 'Close date passed: ' : 'Close by '}${formatISODate(deal.expectedCloseDate)}`
                : 'No close date yet'
              : `${deal.stage === 'WON' ? 'Signed' : 'Lost'} ${formatISODate(deal.closedDate)}`}
          </dd>
        </div>
        <div className="flex items-center gap-1.5">
          <UserIcon className="h-3.5 w-3.5 shrink-0" />
          <dt className="sr-only">Owner</dt>
          <dd>
            {deal.ownerName}
            {open && ` · ${deal.daysInStage} ${deal.daysInStage === 1 ? 'day' : 'days'} in stage`}
          </dd>
        </div>
        {deal.stage === 'LOST' && deal.lostReason && (
          <div>
            <dt className="sr-only">Lost reason</dt>
            <dd>Reason: {LOST_REASON_LABELS[deal.lostReason]}</dd>
          </div>
        )}
        {open && !deal.nextFollowUpDate && (
          <div>
            <dt className="sr-only">Next follow-up</dt>
            <dd className="text-[var(--status-warning-text)]">No follow-up planned</dd>
          </div>
        )}
      </dl>

      {canManage && (
        <div className="mt-3 flex items-center gap-2 border-t border-[var(--border)] pt-2.5">
          {canMove && (
            <>
              <label htmlFor={`move-${deal.id}`} className="sr-only">
                Move {deal.name} to stage
              </label>
              <select
                id={`move-${deal.id}`}
                value=""
                onChange={(e) => e.target.value && onMove(deal, e.target.value as OpportunityStage)}
                className="min-w-0 flex-1 cursor-pointer rounded-md border border-[var(--border)] bg-[var(--surface)] px-2 py-1 text-xs text-[var(--text)] focus:border-[var(--btn-primary)] focus:ring-2 focus:ring-[var(--tag-bg)] focus:outline-none"
              >
                <option value="">Move to…</option>
                {stagesOf(deal.pipeline).filter((s) => s !== deal.stage && (open || isOpenStage(s))).map((s) => (
                  <option key={s} value={s}>
                    {STAGE_LABELS[s]}
                  </option>
                ))}
              </select>
            </>
          )}
          <button
            type="button"
            onClick={() => onEdit(deal)}
            aria-label={`Edit ${deal.name}`}
            className="inline-flex shrink-0 items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--link)] transition hover:bg-[var(--table-header-bg)] cursor-pointer"
          >
            <Pencil className="h-3.5 w-3.5" />
            {open ? 'Edit' : 'Details'}
          </button>
          {canDelete && (
            <button
              type="button"
              onClick={() => onDelete(deal)}
              aria-label={`Delete ${deal.name}`}
              title="Delete deal"
              className="shrink-0 rounded-md p-1 text-[var(--status-overdue-text)] transition hover:bg-[var(--status-overdue-bg)] cursor-pointer"
            >
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          )}
        </div>
      )}
      {!canManage && <p className="mt-2.5 text-[11px] text-[var(--text-secondary)]">View only</p>}
    </article>
  );
};

import React, { useState } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import { useChangeStage, useExchangeRate } from '../hooks/usePipeline';
import { formatMoney, formatThb } from '../utils/pipelineMath';
import { isISODate, todayISO } from '../../../utils/dates';
import {
  LOST_REASONS,
  LOST_REASON_LABELS,
  OPPORTUNITY_NOTE_MAX,
  STAGE_LABELS,
  isOpenStage,
  type LostReason,
  type Opportunity,
  type OpportunityStage,
} from '../../../types/opportunity';

interface ChangeStageDialogProps {
  deal: Opportunity;
  // WON, LOST, or an open stage when reopening a Won/Lost deal.
  stage: OpportunityStage;
  onClose: () => void;
  onDone: (deal: Opportunity) => void;
}

const FIELDS = ['finalValue', 'closedDate', 'lostReason', 'note'] as const;
type Field = (typeof FIELDS)[number];
type FieldErrors = Partial<Record<Field, string>>;

export const ChangeStageDialog: React.FC<ChangeStageDialogProps> = ({ deal, stage, onClose, onDone }) => {
  const reopening = !isOpenStage(deal.stage) && isOpenStage(stage);
  const [finalValue, setFinalValue] = useState(String(deal.estimatedValue));
  const [closedDate, setClosedDate] = useState(todayISO());
  const [lostReason, setLostReason] = useState<LostReason | ''>('');
  const [note, setNote] = useState('');
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const changeStage = useChangeStage();
  const rate = useExchangeRate();

  const finalNumber = Number(finalValue);

  const validate = (): FieldErrors => {
    const errors: FieldErrors = {};
    if (stage === 'WON') {
      if (!finalValue || !Number.isFinite(finalNumber) || finalNumber <= 0) errors.finalValue = 'Enter the final value above zero.';
      if (!isISODate(closedDate)) errors.closedDate = 'Choose the date it was signed.';
      else if (closedDate > todayISO()) errors.closedDate = "The signed date can't be in the future.";
    }
    if (stage === 'LOST' && !lostReason) errors.lostReason = 'Choose why the deal was lost.';
    if (note.trim().length > OPPORTUNITY_NOTE_MAX) errors.note = `Keep the note to ${OPPORTUNITY_NOTE_MAX} characters or fewer.`;
    return errors;
  };

  const handleSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    const errors = validate();
    setFieldErrors(errors);
    if (FIELDS.some((f) => errors[f])) return;
    changeStage.mutate(
      {
        id: deal.id,
        input: {
          stage,
          finalValue: stage === 'WON' ? finalNumber : null,
          closedDate: stage === 'WON' ? closedDate : null,
          lostReason: stage === 'LOST' ? (lostReason as LostReason) : null,
          note: note.trim() || null,
        },
      },
      {
        onSuccess: onDone,
        onError: (error) => {
          const apiError = getApiErrorInfo(error);
          const serverErrors: FieldErrors = {};
          apiError.fieldErrors.forEach((detail) => {
            const field = FIELDS.find((f) => f === detail.field);
            if (field) serverErrors[field] = detail.message;
          });
          setFieldErrors(serverErrors);
          if (!FIELDS.some((f) => serverErrors[f])) setFormError(apiError.message);
        },
      }
    );
  };

  const title =
    stage === 'WON' ? 'Mark deal as won' : stage === 'LOST' ? 'Mark deal as lost' : `Reopen deal in ${STAGE_LABELS[stage]}`;
  const confirmLabel = stage === 'WON' ? 'Mark won' : stage === 'LOST' ? 'Mark lost' : 'Reopen deal';

  return (
    <Modal open size="sm" title={title} description={`${deal.name} · ${deal.contactName}`} onClose={onClose} busy={changeStage.isPending}>
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {formError && (
          <div
            role="alert"
            className="flex items-start gap-2 rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{formError}</span>
          </div>
        )}

        {stage === 'WON' && (
          <>
            <p className="text-sm text-[var(--text-secondary)]">
              Won means the client signed and is buying {deal.serviceName}. Record what was agreed.
            </p>
            <FieldShell
              label={`Final value (${deal.currency})`}
              required
              hint={
                deal.currency === 'USD' && finalNumber > 0 && rate.data
                  ? `≈ ${formatThb(finalNumber * rate.data.usdToThb)}. Today’s rate (${rate.data.usdToThb}) is saved with the deal.`
                  : `Estimate was ${formatMoney(deal.estimatedValue, deal.currency)}.`
              }
              error={fieldErrors.finalValue}
            >
              {({ inputId, describedBy, invalid }) => (
                <input
                  id={inputId}
                  type="number"
                  inputMode="decimal"
                  min={0}
                  step="any"
                  value={finalValue}
                  onChange={(e) => setFinalValue(e.target.value)}
                  aria-invalid={invalid}
                  aria-describedby={describedBy}
                  aria-required
                  className={fieldClass(invalid)}
                />
              )}
            </FieldShell>
            <FieldShell label="Signed on" required error={fieldErrors.closedDate}>
              {({ inputId, describedBy, invalid }) => (
                <input
                  id={inputId}
                  type="date"
                  value={closedDate}
                  max={todayISO()}
                  onChange={(e) => setClosedDate(e.target.value)}
                  aria-invalid={invalid}
                  aria-describedby={describedBy}
                  aria-required
                  className={fieldClass(invalid)}
                />
              )}
            </FieldShell>
          </>
        )}

        {stage === 'LOST' && (
          <FieldShell label="Why was it lost?" required error={fieldErrors.lostReason}>
            {({ inputId, describedBy, invalid }) => (
              <select
                id={inputId}
                value={lostReason}
                onChange={(e) => setLostReason(e.target.value as LostReason | '')}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                aria-required
                className={`${fieldClass(invalid)} cursor-pointer`}
              >
                <option value="">Choose a reason</option>
                {LOST_REASONS.map((r) => (
                  <option key={r} value={r}>
                    {LOST_REASON_LABELS[r]}
                  </option>
                ))}
              </select>
            )}
          </FieldShell>
        )}

        {reopening && (
          <p className="text-sm text-[var(--text-secondary)]">
            The deal goes back to {STAGE_LABELS[stage]}. Its {deal.stage === 'WON' ? 'final value, signed date and saved rate' : 'lost reason and date'}{' '}
            will be cleared.
          </p>
        )}

        <FieldShell
          label="Note"
          hint="Optional. Saved in the stage history."
          error={fieldErrors.note}
          count={{ value: note.trim().length, max: OPPORTUNITY_NOTE_MAX }}
        >
          {({ inputId, describedBy, invalid }) => (
            <textarea
              id={inputId}
              rows={2}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={`${fieldClass(invalid)} resize-y`}
            />
          )}
        </FieldShell>

        <div className="flex flex-col-reverse gap-2 border-t border-[var(--border)] pt-4 sm:flex-row sm:justify-end">
          <Button variant="secondary" onClick={onClose} disabled={changeStage.isPending}>
            Cancel
          </Button>
          <Button type="submit" variant={stage === 'LOST' ? 'danger' : 'primary'} loading={changeStage.isPending}>
            {confirmLabel}
          </Button>
        </div>
      </form>
    </Modal>
  );
};

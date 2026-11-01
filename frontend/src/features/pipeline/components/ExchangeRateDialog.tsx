import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import { useSetExchangeRate } from '../hooks/usePipeline';
import { formatISODate } from '../../../utils/dates';
import { EXCHANGE_RATE_MAX, EXCHANGE_RATE_MIN, type ExchangeRate } from '../../../types/opportunity';

interface ExchangeRateDialogProps {
  current: ExchangeRate;
  onClose: () => void;
  onSaved: (rate: ExchangeRate) => void;
}

export const ExchangeRateDialog: React.FC<ExchangeRateDialogProps> = ({ current, onClose, onSaved }) => {
  const [value, setValue] = useState(String(current.usdToThb));
  const [error, setError] = useState<string | null>(null);
  const save = useSetExchangeRate();

  const handleSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const rate = Number(value);
    if (!value || !Number.isFinite(rate) || rate < EXCHANGE_RATE_MIN || rate > EXCHANGE_RATE_MAX) {
      setError(`Enter a rate from ${EXCHANGE_RATE_MIN} to ${EXCHANGE_RATE_MAX}.`);
      return;
    }
    setError(null);
    save.mutate(rate, {
      onSuccess: onSaved,
      onError: (e) => {
        const info = getApiErrorInfo(e);
        setError(info.fieldErrors[0]?.message ?? info.message);
      },
    });
  };

  return (
    <Modal
      open
      size="sm"
      title="USD to THB rate"
      description={`Last set by ${current.updatedByName} on ${formatISODate(current.updatedDate)}.`}
      onClose={onClose}
      busy={save.isPending}
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        <FieldShell
          label="THB for 1 USD"
          required
          hint="Used to add USD deals into THB totals. Won deals keep the rate from the day they were won."
          error={error ?? undefined}
        >
          {({ inputId, describedBy, invalid }) => (
            <input
              id={inputId}
              type="number"
              inputMode="decimal"
              step="0.0001"
              min={EXCHANGE_RATE_MIN}
              max={EXCHANGE_RATE_MAX}
              value={value}
              onChange={(e) => setValue(e.target.value)}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              aria-required
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>
        <div className="flex flex-col-reverse gap-2 border-t border-[var(--border)] pt-4 sm:flex-row sm:justify-end">
          <Button variant="secondary" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" loading={save.isPending}>
            Save rate
          </Button>
        </div>
      </form>
    </Modal>
  );
};

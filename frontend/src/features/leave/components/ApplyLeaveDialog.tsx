import React, { useEffect, useRef, useState } from 'react';
import { AlertCircle, AlertTriangle, Info } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import { leaveApi } from '../../../api/leaveApi';
import { filesApi } from '../../../api/filesApi';
import { formatISODate, isISODate, todayISO } from '../../../utils/dates';
import type { ApplyLeaveDTO, EmploymentType, LeavePreview, LeaveType, PartOfDay } from '../../../types/leave';
import { formatDays, LEAVE_TYPE_LABEL } from '../utils/leaveFormat';
import { useApplyLeave } from '../hooks/useLeave';

const REASON_MAX = 1000;
const FIELDS = ['leaveType', 'startDate', 'endDate', 'partOfDay', 'reason', 'attachmentFileId'] as const;
type Field = (typeof FIELDS)[number];

interface ApplyLeaveDialogProps {
  employmentType: EmploymentType | null;
  onClose: () => void;
  onApplied: (message: string) => void;
}

interface Values {
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  partOfDay: PartOfDay;
  reason: string;
}

export const ApplyLeaveDialog: React.FC<ApplyLeaveDialogProps> = ({ employmentType, onClose, onApplied }) => {
  const apply = useApplyLeave();
  const [values, setValues] = useState<Values>({
    leaveType: 'PERSONAL',
    startDate: todayISO(),
    endDate: todayISO(),
    partOfDay: 'FULL',
    reason: '',
  });
  const [file, setFile] = useState<File | null>(null);
  const [previewResult, setPreview] = useState<LeavePreview | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<Field, string>>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);
  const previewSeq = useRef(0);

  const singleDay = values.startDate !== '' && values.startDate === values.endDate;
  const isSick = values.leaveType === 'SICK';

  const dto = (): ApplyLeaveDTO => ({
    leaveType: values.leaveType,
    startDate: values.startDate,
    endDate: values.endDate,
    partOfDay: singleDay ? values.partOfDay : 'FULL',
    reason: values.reason.trim() || null,
  });

  // Ask the server what this request would use, shortly after the person stops typing.
  useEffect(() => {
    if (!isISODate(values.startDate) || !isISODate(values.endDate)) return;
    const seq = ++previewSeq.current;
    const timer = setTimeout(() => {
      leaveApi
        .preview(dto())
        .then((result) => {
          if (seq === previewSeq.current) setPreview(result);
        })
        .catch(() => {
          if (seq === previewSeq.current) setPreview(null);
        });
    }, 300);
    return () => clearTimeout(timer);
    // dto() is derived from values.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [values]);

  const set =
    (field: keyof Values) =>
    (event: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) => {
      const value = event.target.value;
      setValues((prev) => {
        const next = { ...prev, [field]: value } as Values;
        // Keep the last day on or after the first day as the first day moves.
        if (field === 'startDate' && isISODate(value) && (!isISODate(prev.endDate) || prev.endDate < value)) {
          next.endDate = value;
        }
        return next;
      });
      setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
      setFormError(null);
    };

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    setFieldErrors({});
    setFormError(null);

    const local: Partial<Record<Field, string>> = {};
    if (!isISODate(values.startDate)) local.startDate = 'Choose the first day of leave.';
    if (!isISODate(values.endDate)) local.endDate = 'Choose the last day of leave.';
    if (values.leaveType === 'PERSONAL' && !values.reason.trim()) local.reason = 'Please give a reason for Personal Leave.';
    if (values.reason.length > REASON_MAX) local.reason = `Keep the reason under ${REASON_MAX} characters.`;
    if (Object.keys(local).length) {
      setFieldErrors(local);
      return;
    }

    let attachmentFileId: string | null = null;
    if (file) {
      setUploading(true);
      try {
        attachmentFileId = (await filesApi.uploadFile(file)).id;
      } catch (error) {
        setUploading(false);
        setFieldErrors({ attachmentFileId: `The file couldn't be uploaded: ${getApiErrorInfo(error).message}` });
        return;
      }
      setUploading(false);
    }

    apply.mutate(
      { ...dto(), attachmentFileId },
      {
        onSuccess: (saved) => {
          const what = `${LEAVE_TYPE_LABEL[saved.leaveType]}, ${formatDays(saved.workingDays)}`;
          onApplied(
            saved.status === 'PENDING' || saved.status === 'PENDING_FINAL'
              ? `${what} sent to ${saved.waitingForName ?? 'the approver'} for approval.`
              : saved.status === 'RECORDED'
                ? `${what} recorded. Get well soon.`
                : `${what} approved.`
          );
        },
        onError: (error) => {
          const info = getApiErrorInfo(error);
          const server: Partial<Record<Field, string>> = {};
          info.fieldErrors.forEach((d) => {
            if ((FIELDS as readonly string[]).includes(d.field) && !server[d.field as Field]) {
              server[d.field as Field] = d.message;
            }
          });
          setFieldErrors(server);
          if (!Object.keys(server).length) setFormError(info.message);
        },
      }
    );
  };

  const busy = apply.isPending || uploading;
  // Only show the preview while both dates are filled in.
  const preview = isISODate(values.startDate) && isISODate(values.endDate) ? previewResult : null;
  // Errors the preview found that aren't tied to a field shown above (e.g. not enough balance).
  const previewFormErrors = (preview?.errors ?? []).filter((e) => !(FIELDS as readonly string[]).includes(e.field));
  const previewFieldError = (field: Field) => preview?.errors.find((e) => e.field === field)?.message;

  return (
    <Modal
      open
      title="Apply for leave"
      description="Personal and Annual Leave need a first and a final approval. Sick Leave is recorded straight away."
      onClose={onClose}
      busy={busy}
    >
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

        <FieldShell label="Type of leave" required error={fieldErrors.leaveType ?? previewFieldError('leaveType')}>
          {({ inputId, describedBy, invalid }) => (
            <select
              id={inputId}
              value={values.leaveType}
              onChange={set('leaveType')}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            >
              <option value="PERSONAL">Personal Leave</option>
              {employmentType !== 'INTERN' && <option value="ANNUAL">Annual Leave</option>}
              <option value="SICK">Sick Leave</option>
            </select>
          )}
        </FieldShell>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <FieldShell label="First day" required error={fieldErrors.startDate ?? previewFieldError('startDate')}>
            {({ inputId, describedBy, invalid }) => (
              <input
                id={inputId}
                type="date"
                value={values.startDate}
                onChange={set('startDate')}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={fieldClass(invalid)}
              />
            )}
          </FieldShell>
          <FieldShell label="Last day" required error={fieldErrors.endDate ?? previewFieldError('endDate')}>
            {({ inputId, describedBy, invalid }) => (
              <input
                id={inputId}
                type="date"
                value={values.endDate}
                min={values.startDate || undefined}
                onChange={set('endDate')}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={fieldClass(invalid)}
              />
            )}
          </FieldShell>
        </div>

        {singleDay && (
          <FieldShell label="How much of the day" error={fieldErrors.partOfDay ?? previewFieldError('partOfDay')}>
            {({ inputId, describedBy, invalid }) => (
              <select
                id={inputId}
                value={values.partOfDay}
                onChange={set('partOfDay')}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={fieldClass(invalid)}
              >
                <option value="FULL">Full day</option>
                <option value="MORNING">Morning (half day)</option>
                <option value="AFTERNOON">Afternoon (half day)</option>
              </select>
            )}
          </FieldShell>
        )}

        <FieldShell
          label="Reason"
          required={values.leaveType === 'PERSONAL'}
          hint={values.leaveType === 'PERSONAL' ? 'Your manager sees this.' : 'Optional.'}
          error={fieldErrors.reason ?? previewFieldError('reason')}
          count={{ value: values.reason.length, max: REASON_MAX }}
        >
          {({ inputId, describedBy, invalid }) => (
            <textarea
              id={inputId}
              rows={3}
              value={values.reason}
              onChange={set('reason')}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>

        <FieldShell
          label="Attachment"
          hint={isSick ? 'Optional, e.g. a medical certificate.' : 'Optional.'}
          error={fieldErrors.attachmentFileId}
        >
          {({ inputId, describedBy, invalid }) => (
            <input
              id={inputId}
              type="file"
              accept=".pdf,.jpg,.jpeg,.png,.doc,.docx"
              onChange={(e) => {
                setFile(e.target.files?.[0] ?? null);
                setFieldErrors((prev) => ({ ...prev, attachmentFileId: undefined }));
              }}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className="block w-full text-sm text-[var(--text-secondary)] file:mr-3 file:rounded-md file:border-0 file:bg-[var(--btn-secondary-bg)] file:px-3 file:py-1.5 file:text-sm file:font-medium file:text-[var(--btn-secondary-text)]"
            />
          )}
        </FieldShell>

        {preview && (
          <div
            aria-live="polite"
            className="space-y-2 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-2.5 text-sm"
          >
            <p className="flex items-start gap-2 text-[var(--text)]">
              <Info className="mt-0.5 h-4 w-4 shrink-0 text-[var(--btn-primary)]" />
              <span>
                <strong>{formatDays(preview.workingDays)}</strong> of {LEAVE_TYPE_LABEL[values.leaveType]}
                {preview.remainingAfter !== null && preview.remainingBefore !== null && (
                  <> · {formatDays(Math.max(preview.remainingAfter, 0))} left after this</>
                )}
                {preview.holidaysInRange.length > 0 && (
                  <>
                    {' '}
                    (not counting{' '}
                    {preview.holidaysInRange.map((h) => `${h.name}, ${formatISODate(h.date)}`).join('; ')})
                  </>
                )}
              </span>
            </p>
            {previewFormErrors.map((e) => (
              <p key={e.message} className="flex items-start gap-2 text-[var(--status-overdue-text)]">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{e.message}</span>
              </p>
            ))}
            {preview.warnings.map((w) => (
              <p key={w} className="flex items-start gap-2 text-[var(--status-warning-text)]">
                <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{w}</span>
              </p>
            ))}
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            {isSick ? 'Record sick leave' : 'Send for approval'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};

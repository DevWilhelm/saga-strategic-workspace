import React, { useEffect, useState } from 'react';
import { CheckCircle2, Pencil, Plus, Settings2, Trash2 } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { Modal } from '../../../components/common/Modal';
import { Skeleton } from '../../../components/common/Skeleton';
import { getApiErrorInfo } from '../../../api/errors';
import { formatISODate, isISODate } from '../../../utils/dates';
import type { LeaveSettings, PublicHoliday } from '../../../types/leave';
import { useDeleteHoliday, useLeaveSettings, usePublicHolidays, useSaveHoliday, useSaveLeaveSettings } from '../hooks/useLeave';
import { useUserOptions } from '../../users/hooks/useUsers';

const THIS_YEAR = new Date().getFullYear();

const SETTING_FIELDS: Array<{ key: keyof LeaveSettings; label: string; hint: string }> = [
  { key: 'personalDays', label: 'Personal Leave days a year', hint: 'Everyone, interns included.' },
  { key: 'annualDays', label: 'Annual Leave days a year', hint: 'Employees only.' },
  {
    key: 'annualWaitMonthsAfterProbation',
    label: 'Months before Annual Leave',
    hint: 'Counted from the day after probation ends (or the start date if there is none).',
  },
  { key: 'noticeWorkingDays', label: 'Notice (working days)', hint: 'Shorter notice shows a warning; the manager decides.' },
  { key: 'sickBackdateDays', label: 'Sick Leave can be recorded up to (days back)', hint: 'For recording sick days afterwards.' },
];

export const LeaveSettingsPage: React.FC = () => {
  const settings = useLeaveSettings();
  const saveSettings = useSaveLeaveSettings();
  const [year, setYear] = useState(THIS_YEAR);
  const holidays = usePublicHolidays(year);
  const deleteHoliday = useDeleteHoliday();

  const [editing, setEditing] = useState<PublicHoliday | 'new' | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<PublicHoliday | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [pageError, setPageError] = useState<string | null>(null);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 6000);
    return () => clearTimeout(timer);
  }, [notice]);

  return (
    <div className="space-y-8">
      <div>
        <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
          <Settings2 className="h-5 w-5 text-[var(--btn-primary)]" />
          Leave Settings
        </h1>
        <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
          The numbers the leave rules use, and the public holidays that don't count as leave days.
        </p>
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

      <section aria-labelledby="entitlements" className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
        <h2 id="entitlements" className="text-base font-semibold text-[var(--text)]">
          Approvers, entitlements and notice
        </h2>
        {!settings.data ? (
          <Skeleton className="mt-4 h-40 w-full" />
        ) : (
          <SettingsForm
            initial={settings.data}
            saving={saveSettings.isPending}
            onSave={(values) =>
              saveSettings.mutate(values, {
                onSuccess: () => {
                  setPageError(null);
                  setNotice('Leave settings saved. Balances use the new numbers straight away.');
                },
                onError: (e) => setPageError(getApiErrorInfo(e).message),
              })
            }
          />
        )}
      </section>

      <section aria-labelledby="holidays" className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <h2 id="holidays" className="text-base font-semibold text-[var(--text)]">
            Public holidays
          </h2>
          <div className="flex shrink-0 items-center gap-2">
            <label className="sr-only" htmlFor="holiday-year">
              Year
            </label>
            <select
              id="holiday-year"
              value={year}
              onChange={(e) => setYear(Number(e.target.value))}
              className="rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-sm text-[var(--text)]"
            >
              {[THIS_YEAR - 1, THIS_YEAR, THIS_YEAR + 1].map((y) => (
                <option key={y} value={y}>
                  {y}
                </option>
              ))}
            </select>
            <Button icon={Plus} onClick={() => setEditing('new')}>
              Add holiday
            </Button>
          </div>
        </div>
        {holidays.isLoading ? (
          <Skeleton className="mt-4 h-24 w-full" />
        ) : (holidays.data ?? []).length === 0 ? (
          <p className="mt-4 text-sm text-[var(--text-secondary)]">
            No public holidays for {year} yet. Leave on any weekday counts until you add them.
          </p>
        ) : (
          <ul className="mt-4 divide-y divide-[var(--border)]">
            {holidays.data!.map((h) => (
              <li key={h.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                <span>
                  <span className="font-medium text-[var(--text)]">{h.name}</span>
                  <span className="ml-2 text-[var(--text-secondary)]">
                    {new Date(`${h.date}T00:00:00`).toLocaleDateString('en-GB', { weekday: 'short' })} {formatISODate(h.date)}
                  </span>
                </span>
                <span className="flex gap-1">
                  <Button variant="secondary" icon={Pencil} onClick={() => setEditing(h)} aria-label={`Edit ${h.name}`} />
                  <Button variant="secondary" icon={Trash2} onClick={() => setDeleteTarget(h)} aria-label={`Delete ${h.name}`} />
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>

      {editing && (
        <HolidayDialog
          holiday={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={(message) => {
            setEditing(null);
            setPageError(null);
            setNotice(message);
          }}
        />
      )}
      <ConfirmDialog
        isOpen={!!deleteTarget}
        title="Delete this holiday?"
        message={
          deleteTarget
            ? `${deleteTarget.name}, ${formatISODate(deleteTarget.date)}. Leave already taken keeps its day count; new requests on that day will count it.`
            : ''
        }
        confirmLabel="Delete"
        isDestructive
        isLoading={deleteHoliday.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          const target = deleteTarget;
          deleteHoliday.mutate(target.id, {
            onSuccess: () => {
              setDeleteTarget(null);
              setNotice(`${target.name} was deleted.`);
            },
            onError: (e) => {
              setDeleteTarget(null);
              setPageError(getApiErrorInfo(e).message);
            },
          });
        }}
        onClose={() => setDeleteTarget(null)}
      />
    </div>
  );
};

const HolidayDialog: React.FC<{
  holiday: PublicHoliday | null;
  onClose: () => void;
  onSaved: (message: string) => void;
}> = ({ holiday, onClose, onSaved }) => {
  const save = useSaveHoliday();
  const [date, setDate] = useState(holiday?.date ?? '');
  const [name, setName] = useState(holiday?.name ?? '');
  const [errors, setErrors] = useState<{ date?: string; name?: string; form?: string }>({});

  const submit = (event: React.FormEvent) => {
    event.preventDefault();
    const local: typeof errors = {};
    if (!isISODate(date)) local.date = 'Choose the date.';
    if (!name.trim()) local.name = "Enter the holiday's name.";
    setErrors(local);
    if (Object.keys(local).length) return;
    save.mutate(
      { id: holiday?.id, holiday: { date, name: name.trim() } },
      {
        onSuccess: (saved) => onSaved(`${saved.name}, ${formatISODate(saved.date)}, ${holiday ? 'saved' : 'added'}.`),
        onError: (e) => {
          const info = getApiErrorInfo(e);
          const field = info.fieldErrors[0]?.field;
          setErrors(field === 'date' || field === 'name' ? { [field]: info.fieldErrors[0].message } : { form: info.message });
        },
      }
    );
  };

  return (
    <Modal open size="sm" title={holiday ? 'Edit public holiday' : 'Add public holiday'} onClose={onClose} busy={save.isPending}>
      <form onSubmit={submit} noValidate className="space-y-4">
        {errors.form && (
          <p role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2 text-sm text-[var(--status-overdue-text)]">
            {errors.form}
          </p>
        )}
        <FieldShell label="Date" required error={errors.date}>
          {({ inputId, describedBy, invalid }) => (
            <input
              id={inputId}
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>
        <FieldShell label="Name" required error={errors.name} count={{ value: name.length, max: 120 }}>
          {({ inputId, describedBy, invalid }) => (
            <input
              id={inputId}
              type="text"
              maxLength={120}
              placeholder="e.g. Songkran"
              value={name}
              onChange={(e) => setName(e.target.value)}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" loading={save.isPending}>
            {holiday ? 'Save' : 'Add holiday'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};

const SettingsForm: React.FC<{
  initial: LeaveSettings;
  saving: boolean;
  onSave: (values: LeaveSettings) => void;
}> = ({ initial, saving, onSave }) => {
  const [form, setForm] = useState<Record<keyof LeaveSettings, string>>(
    () => Object.fromEntries(SETTING_FIELDS.map((f) => [f.key, String(initial[f.key])])) as Record<keyof LeaveSettings, string>
  );
  const [errors, setErrors] = useState<Partial<Record<keyof LeaveSettings, string>>>({});
  const users = useUserOptions(true);   // approvers may be leave-only users (D4)
  const [approvers, setApprovers] = useState({ first: initial.firstApproverId ?? '', final: initial.finalApproverId ?? '' });

  const submit = (event: React.FormEvent) => {
    event.preventDefault();
    const found: Partial<Record<keyof LeaveSettings, string>> = {};
    if (approvers.first && approvers.first === approvers.final) {
      found.finalApproverId = 'The first and final approver must be different people.';
    }
    SETTING_FIELDS.forEach(({ key }) => {
      const v = Number(form[key]);
      if (form[key].trim() === '' || !Number.isInteger(v) || v < 0 || v > 366) found[key] = 'Enter a whole number from 0 to 366.';
    });
    setErrors(found);
    if (Object.keys(found).length) return;
    onSave({
      ...(Object.fromEntries(SETTING_FIELDS.map((f) => [f.key, Number(form[f.key])])) as unknown as LeaveSettings),
      firstApproverId: approvers.first || null,
      finalApproverId: approvers.final || null,
    });
  };

  return (
    <form onSubmit={submit} noValidate className="mt-4 space-y-4">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        {([
          { key: 'first', field: 'firstApproverId', label: 'First approver', hint: 'Approves Personal and Annual Leave first.' },
          {
            key: 'final',
            field: 'finalApproverId',
            label: 'Final approver',
            hint: 'Gives the final approval. After it, only this person can cancel the leave.',
          },
        ] as const).map((a) => (
          <FieldShell key={a.key} label={a.label} required hint={a.hint} error={errors[a.field]}>
            {({ inputId, describedBy, invalid }) => (
              <select
                id={inputId}
                value={approvers[a.key]}
                onChange={(e) => {
                  setApprovers({ ...approvers, [a.key]: e.target.value });
                  setErrors((prev) => ({ ...prev, firstApproverId: undefined, finalApproverId: undefined }));
                }}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={fieldClass(invalid)}
              >
                <option value="">Not set</option>
                {(users.data ?? []).map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.name}
                  </option>
                ))}
              </select>
            )}
          </FieldShell>
        ))}
        {SETTING_FIELDS.map((f) => (
          <FieldShell key={f.key} label={f.label} hint={f.hint} error={errors[f.key]}>
            {({ inputId, describedBy, invalid }) => (
              <input
                id={inputId}
                type="number"
                min={0}
                max={366}
                step={1}
                value={form[f.key]}
                onChange={(e) => {
                  setForm({ ...form, [f.key]: e.target.value });
                  setErrors((prev) => ({ ...prev, [f.key]: undefined }));
                }}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={fieldClass(invalid)}
              />
            )}
          </FieldShell>
        ))}
      </div>
      <div className="flex justify-end">
        <Button type="submit" loading={saving}>
          Save settings
        </Button>
      </div>
    </form>
  );
};

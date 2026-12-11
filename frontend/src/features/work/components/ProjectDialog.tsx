import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import { useAuth } from '../../../context/AuthContext';
import { AccountPicker } from '../../accounts/components/AccountPicker';
import type { WorkProject, WorkProjectInput, WorkProjectStatus } from '../../../types/work';
import { useSaveProject, useWorkPeople } from '../hooks/useWork';
import { PROJECT_STATUS_LABEL } from '../utils/workFormat';

/** Create or change a project (Admins and Super Admins, SPEC.md 12.2 W13). */
export const ProjectDialog: React.FC<{ project: WorkProject | null; onClose: () => void }> = ({ project, onClose }) => {
  const { user } = useAuth();
  const crm = user?.crmAccess !== false;
  const people = useWorkPeople();
  const save = useSaveProject();
  const [form, setForm] = useState<WorkProjectInput>(() => ({
    name: project?.name ?? '',
    code: project?.code ?? '',
    clientName: project?.clientName ?? '',
    accountId: project?.accountId ?? null,
    status: project?.status ?? 'ACTIVE',
    leadId: project?.lead?.id ?? null,
    description: project?.description ?? '',
  }));
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const set = (patch: Partial<WorkProjectInput>) => setForm((f) => ({ ...f, ...patch }));

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const local: Record<string, string> = {};
    if (!form.name.trim()) local.name = 'Enter a name.';
    if (!/^[A-Za-z0-9&_-]{1,10}$/.test(form.code.trim())) local.code = 'Use 1–10 letters, digits, &, _ or -, without spaces.';
    setErrors(local);
    if (Object.keys(local).length) return;
    setFormError(null);
    save.mutate(
      { id: project?.id, input: { ...form, name: form.name.trim(), code: form.code.trim().toUpperCase() } },
      {
        onSuccess: onClose,
        onError: (err) => {
          const info = getApiErrorInfo(err);
          if (info.fieldErrors.length) setErrors(Object.fromEntries(info.fieldErrors.map((f) => [f.field, f.message])));
          else setFormError(info.message);
        },
      }
    );
  };

  return (
    <Modal
      open
      title={project ? 'Edit project' : 'New project'}
      description="People tag their update lines and tasks with the project's code."
      onClose={onClose}
      busy={save.isPending}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" form="project-form" loading={save.isPending}>{project ? 'Save' : 'Create project'}</Button>
        </>
      }
    >
      <form id="project-form" onSubmit={submit} noValidate className="space-y-4">
        {formError && (
          <p role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2 text-sm text-[var(--status-overdue-text)]">{formError}</p>
        )}
        <div className="grid gap-4 sm:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
          <FieldShell label="Name" required error={errors.name}>
            {({ inputId, invalid }) => (
              <input id={inputId} className={fieldClass(invalid)} maxLength={120} value={form.name} onChange={(e) => set({ name: e.target.value })} autoFocus />
            )}
          </FieldShell>
          <FieldShell label="Code" required hint="e.g. AB" error={errors.code}>
            {({ inputId, describedBy, invalid }) => (
              <input id={inputId} aria-describedby={describedBy} className={`${fieldClass(invalid)} uppercase`} maxLength={10} value={form.code}
                onChange={(e) => set({ code: e.target.value })} />
            )}
          </FieldShell>
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <FieldShell label="Client" error={errors.clientName}>
            {({ inputId, invalid }) => (
              <input id={inputId} className={fieldClass(invalid)} maxLength={150} value={form.clientName} onChange={(e) => set({ clientName: e.target.value })} />
            )}
          </FieldShell>
          <FieldShell label="Status" error={errors.status}>
            {({ inputId, invalid }) => (
              <select id={inputId} className={fieldClass(invalid)} value={form.status} onChange={(e) => set({ status: e.target.value as WorkProjectStatus })}>
                {(Object.keys(PROJECT_STATUS_LABEL) as WorkProjectStatus[]).map((s) => <option key={s} value={s}>{PROJECT_STATUS_LABEL[s]}</option>)}
              </select>
            )}
          </FieldShell>
          <FieldShell label="Lead" error={errors.leadId}>
            {({ inputId, invalid }) => (
              <select id={inputId} className={fieldClass(invalid)} value={form.leadId ?? ''} onChange={(e) => set({ leadId: e.target.value || null })}>
                <option value="">No lead</option>
                {(people.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
              </select>
            )}
          </FieldShell>
          {crm && (
            <FieldShell label="CRM account" hint="Optional. Only CRM users see this link." error={errors.accountId}>
              {({ inputId, describedBy, invalid }) => (
                <AccountPicker id={inputId} describedBy={describedBy} invalid={invalid} clearable value={form.accountId ?? ''}
                  selectedName={project?.accountName} onChange={(a) => set({ accountId: a?.id ?? null })} />
              )}
            </FieldShell>
          )}
        </div>
        <FieldShell label="Description" error={errors.description} count={{ value: form.description.length, max: 2000 }}>
          {({ inputId, invalid }) => (
            <textarea id={inputId} rows={3} className={fieldClass(invalid)} maxLength={2000} value={form.description} onChange={(e) => set({ description: e.target.value })} />
          )}
        </FieldShell>
        {form.status === 'CLOSED' && (
          <p className="text-xs text-[var(--text-secondary)]">Closed projects keep their history but can't be picked for new lines or tasks.</p>
        )}
      </form>
    </Modal>
  );
};

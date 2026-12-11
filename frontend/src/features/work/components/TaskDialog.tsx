import React, { useState } from 'react';
import { Trash2 } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import { useAuth } from '../../../context/AuthContext';
import { TASK_STATUSES, type WorkTask, type WorkTaskInput } from '../../../types/work';
import { useDeleteTask, useSaveTask, useTask, useWorkPeople, useWorkProjects } from '../hooks/useWork';
import { ProjectChip } from './WorkBadges';
import { TASK_STATUS_LABEL, dayLabel } from '../utils/workFormat';

interface TaskDialogProps {
  open: boolean;
  /** The task to change; none for a new one. */
  taskId: string | null;
  /** Starting values for a new task (e.g. the project from the project page). */
  defaults?: Partial<WorkTaskInput>;
  onClose: () => void;
}

const fromTask = (t: WorkTask): WorkTaskInput => ({
  title: t.title,
  notes: t.notes ?? '',
  projectId: t.project?.id ?? null,
  assigneeId: t.assignee.id,
  reviewerId: t.reviewer?.id ?? null,
  dueDate: t.dueDate,
  status: t.status,
  urgent: t.urgent,
});

/** Create or change a task (SPEC.md, 12.2 W7). Opens read-only for people who can't change it. */
export const TaskDialog: React.FC<TaskDialogProps> = ({ open, taskId, defaults, onClose }) => {
  const detail = useTask(open ? taskId : null);
  if (!open) return null;
  if (taskId && !detail.data) {
    return (
      <Modal open title="Task" onClose={onClose}>
        <p className="text-sm text-[var(--text-secondary)]">
          {detail.isError ? getApiErrorInfo(detail.error).message : 'Loading…'}
        </p>
      </Modal>
    );
  }
  return (
    <TaskForm
      key={taskId ?? 'new'}
      task={detail.data?.task ?? null}
      mentions={detail.data?.mentions ?? []}
      defaults={defaults}
      onClose={onClose}
    />
  );
};

const TaskForm: React.FC<{
  task: WorkTask | null;
  mentions: NonNullable<ReturnType<typeof useTask>['data']>['mentions'];
  defaults?: Partial<WorkTaskInput>;
  onClose: () => void;
}> = ({ task, mentions, defaults, onClose }) => {
  const { user } = useAuth();
  const people = useWorkPeople();
  const projects = useWorkProjects();
  const save = useSaveTask();
  const remove = useDeleteTask();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [form, setForm] = useState<WorkTaskInput>(() =>
    task
      ? fromTask(task)
      : {
          title: '',
          notes: '',
          projectId: null,
          assigneeId: user?.id ?? null,
          reviewerId: null,
          dueDate: null,
          status: 'TODO',
          urgent: false,
          ...defaults,
        }
  );
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const readOnly = !!task && !task.canEdit;
  const set = (patch: Partial<WorkTaskInput>) => setForm((f) => ({ ...f, ...patch }));

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const local: Record<string, string> = {};
    if (!form.title.trim()) local.title = 'Enter a title.';
    if (!form.assigneeId) local.assigneeId = 'Choose who does it.';
    if (form.reviewerId && form.reviewerId === form.assigneeId) local.reviewerId = 'Choose someone other than the assignee, or no reviewer.';
    setErrors(local);
    if (Object.keys(local).length) return;
    setFormError(null);
    save.mutate(
      { id: task?.id, input: { ...form, title: form.title.trim() } },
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

  const projectOptions = (projects.data ?? []).filter((p) => p.status !== 'CLOSED' || p.id === form.projectId);
  const title = task ? (readOnly ? 'Task' : 'Edit task') : 'New task';

  return (
    <>
      <Modal
        open
        title={title}
        description={task ? `Created by ${task.createdBy.name}` : 'Anyone can create a task and give it to anyone.'}
        onClose={onClose}
        busy={save.isPending}
        footer={
          <div className="flex w-full items-center gap-2">
            {task?.canDelete && (
              <Button variant="secondary" icon={Trash2} onClick={() => setConfirmDelete(true)}>
                Delete
              </Button>
            )}
            <div className="ml-auto flex gap-2">
              <Button variant="secondary" onClick={onClose}>
                {readOnly ? 'Close' : 'Cancel'}
              </Button>
              {!readOnly && (
                <Button type="submit" form="task-form" loading={save.isPending}>
                  {task ? 'Save' : 'Create task'}
                </Button>
              )}
            </div>
          </div>
        }
      >
        <form id="task-form" onSubmit={submit} className="space-y-4" noValidate>
          {readOnly && (
            <p className="rounded-lg bg-[var(--status-info-bg)] px-3 py-2 text-xs text-[var(--status-info-text)]">
              Only the people on this task, its creator and Admins can change it.
            </p>
          )}
          {formError && (
            <p role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2 text-sm text-[var(--status-overdue-text)]">
              {formError}
            </p>
          )}
          <fieldset disabled={readOnly} className="space-y-4">
            <FieldShell label="Title" required error={errors.title} count={{ value: form.title.length, max: 200 }}>
              {({ inputId, describedBy, invalid }) => (
                <input id={inputId} aria-describedby={describedBy} aria-invalid={invalid} className={fieldClass(invalid)}
                  value={form.title} maxLength={200} onChange={(e) => set({ title: e.target.value })} autoFocus={!task} />
              )}
            </FieldShell>
            <div className="grid gap-4 sm:grid-cols-2">
              <FieldShell label="Project" error={errors.projectId}>
                {({ inputId, invalid }) => (
                  <select id={inputId} className={fieldClass(invalid)} value={form.projectId ?? ''}
                    onChange={(e) => set({ projectId: e.target.value || null })}>
                    <option value="">No project</option>
                    {projectOptions.map((p) => (
                      <option key={p.id} value={p.id}>{`${p.code} · ${p.name}`}</option>
                    ))}
                  </select>
                )}
              </FieldShell>
              <FieldShell label="Due date" error={errors.dueDate}>
                {({ inputId, invalid }) => (
                  <input id={inputId} type="date" className={fieldClass(invalid)} value={form.dueDate ?? ''}
                    onChange={(e) => set({ dueDate: e.target.value || null })} />
                )}
              </FieldShell>
              <FieldShell label="Assignee" required error={errors.assigneeId}>
                {({ inputId, invalid }) => (
                  <select id={inputId} className={fieldClass(invalid)} value={form.assigneeId ?? ''}
                    onChange={(e) => set({ assigneeId: e.target.value || null })}>
                    <option value="">Choose…</option>
                    {(people.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
                  </select>
                )}
              </FieldShell>
              <FieldShell label="Reviewer" hint="Optional. Finished work goes to them first." error={errors.reviewerId}>
                {({ inputId, describedBy, invalid }) => (
                  <select id={inputId} aria-describedby={describedBy} className={fieldClass(invalid)} value={form.reviewerId ?? ''}
                    onChange={(e) => set({ reviewerId: e.target.value || null })}>
                    <option value="">No reviewer</option>
                    {(people.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
                  </select>
                )}
              </FieldShell>
              <FieldShell label="Status" error={errors.status}>
                {({ inputId, invalid }) => (
                  <select id={inputId} className={fieldClass(invalid)} value={form.status}
                    onChange={(e) => set({ status: e.target.value as WorkTaskInput['status'] })}>
                    {TASK_STATUSES.map((s) => <option key={s} value={s}>{TASK_STATUS_LABEL[s]}</option>)}
                  </select>
                )}
              </FieldShell>
              <label className="flex items-center gap-2 self-end pb-2 text-sm font-semibold text-[var(--text)]">
                <input type="checkbox" checked={form.urgent} onChange={(e) => set({ urgent: e.target.checked })} />
                Urgent
              </label>
            </div>
            <FieldShell label="Notes" error={errors.notes} count={{ value: form.notes.length, max: 5000 }}>
              {({ inputId, invalid }) => (
                <textarea id={inputId} rows={3} className={fieldClass(invalid)} value={form.notes} maxLength={5000}
                  onChange={(e) => set({ notes: e.target.value })} />
              )}
            </FieldShell>
          </fieldset>
          {mentions.length > 0 && (
            <div>
              <p className="mb-1 text-sm font-semibold text-[var(--text)]">In daily updates</p>
              <ul className="max-h-40 space-y-1 overflow-y-auto text-xs">
                {mentions.map((m) => (
                  <li key={m.id} className="flex items-start gap-1.5 text-[var(--text)]">
                    <span className="w-28 shrink-0 text-[var(--text-secondary)]">{dayLabel(m.date)}</span>
                    <span className="shrink-0 font-semibold">{m.person.name}</span>
                    <ProjectChip project={m.project} />
                    <span>{m.kind === 'DONE' ? 'Done: ' : 'Next: '}{m.text}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </form>
      </Modal>
      <ConfirmDialog
        isOpen={confirmDelete}
        title="Delete this task?"
        message="The task is removed. Lines in daily updates that mention it keep their text."
        confirmLabel="Delete"
        isDestructive
        isLoading={remove.isPending}
        onClose={() => setConfirmDelete(false)}
        onConfirm={() =>
          task &&
          remove.mutate(task.id, {
            onSuccess: () => {
              setConfirmDelete(false);
              onClose();
            },
            onError: (err) => {
              setConfirmDelete(false);
              setFormError(getApiErrorInfo(err).message);
            },
          })
        }
      />
    </>
  );
};

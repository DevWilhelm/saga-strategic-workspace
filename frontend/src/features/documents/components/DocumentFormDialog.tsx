import React, { useId, useRef, useState } from 'react';
import { AlertCircle, FileUp } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { getApiErrorInfo } from '../../../api/errors';
import {
  DOCUMENT_ACCEPT,
  DOCUMENT_MAX_BYTES,
  type CompanyDocument,
  type DocumentDetails,
  type DocumentVisibility,
} from '../../../types/document';
import { useDocumentProjects, useUpdateDocument, useUploadDocument } from '../hooks/useDocuments';
import { formatBytes } from '../utils/documentFormat';

const TITLE_MAX = 200;
const PROJECT_MAX = 120;
const DESCRIPTION_MAX = 2000;
const ALLOWED = new Set(DOCUMENT_ACCEPT.split(','));

type Field = 'file' | 'title' | 'project' | 'tags' | 'description';

interface DocumentFormDialogProps {
  /** Edit this document's details; without it the dialog uploads a new one. */
  document?: CompanyDocument;
  onClose: () => void;
  onSaved: (message: string) => void;
}

const titleFromFile = (name: string) => name.replace(/\.[^.]+$/, '').slice(0, TITLE_MAX);
const parseTags = (text: string) =>
  [...new Map(text.split(',').map((t) => t.trim()).filter(Boolean).map((t) => [t.toLowerCase(), t])).values()];

/** Upload a document, or edit an existing one's details (SPEC.md, section 11). */
export const DocumentFormDialog: React.FC<DocumentFormDialogProps> = ({ document, onClose, onSaved }) => {
  const isEdit = !!document;
  const upload = useUploadDocument();
  const update = useUpdateDocument();
  const projects = useDocumentProjects();
  const projectListId = useId();
  const fileInput = useRef<HTMLInputElement>(null);

  const [file, setFile] = useState<File | null>(null);
  const [dragging, setDragging] = useState(false);
  const [title, setTitle] = useState(document?.title ?? '');
  const [titleTouched, setTitleTouched] = useState(isEdit);
  const [project, setProject] = useState(document?.project ?? '');
  const [tagsText, setTagsText] = useState((document?.tags ?? []).join(', '));
  const [description, setDescription] = useState(document?.description ?? '');
  const [visibility, setVisibility] = useState<DocumentVisibility>(document?.visibility ?? 'EVERYONE');
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const busy = upload.isPending || update.isPending;

  const chooseFile = (f: File | undefined) => {
    if (!f) return;
    const ext = `.${f.name.split('.').pop()?.toLowerCase() ?? ''}`;
    if (!ALLOWED.has(ext)) {
      setErrors((e) => ({ ...e, file: "This file type isn't allowed. Use PDF, Word, Excel, PowerPoint, an image, text, CSV or ZIP." }));
      return;
    }
    if (f.size > DOCUMENT_MAX_BYTES) {
      setErrors((e) => ({ ...e, file: `This file is ${formatBytes(f.size)}. The limit is 50 MB.` }));
      return;
    }
    setFile(f);
    setErrors((e) => ({ ...e, file: undefined }));
    if (!titleTouched) setTitle(titleFromFile(f.name));
  };

  const submit = (event: React.FormEvent) => {
    event.preventDefault();
    setFormError(null);
    const tags = parseTags(tagsText);
    const local: Partial<Record<Field, string>> = {};
    if (!isEdit && !file) local.file = 'Choose a file to upload.';
    if (isEdit && !title.trim()) local.title = 'Enter a title.';
    if (title.length > TITLE_MAX) local.title = `Keep the title under ${TITLE_MAX} characters.`;
    if (project.length > PROJECT_MAX) local.project = `Keep the project name under ${PROJECT_MAX} characters.`;
    if (tags.length > 10) local.tags = 'Use at most 10 tags.';
    if (tags.some((t) => t.length > 40)) local.tags = 'Keep each tag under 40 characters.';
    if (description.length > DESCRIPTION_MAX) local.description = `Keep the description under ${DESCRIPTION_MAX} characters.`;
    setErrors(local);
    if (Object.keys(local).length) return;

    const details: DocumentDetails = { title, description, project, tags, visibility };
    const onError = (error: Error) => {
      const info = getApiErrorInfo(error);
      const server: Partial<Record<Field, string>> = {};
      info.fieldErrors.forEach((d) => {
        if (['file', 'title', 'project', 'tags', 'description'].includes(d.field)) server[d.field as Field] ??= d.message;
      });
      setErrors(server);
      if (!Object.keys(server).length) setFormError(info.message);
    };
    if (isEdit) {
      update.mutate({ id: document.id, details }, { onSuccess: (d) => onSaved(`Saved "${d.title}".`), onError });
    } else {
      upload.mutate({ file: file!, details }, { onSuccess: (d) => onSaved(`Uploaded "${d.title}".`), onError });
    }
  };

  return (
    <Modal
      open
      title={isEdit ? 'Edit document details' : 'Upload a document'}
      description={isEdit ? document.fileName : 'PDF, Word, Excel, PowerPoint, images, text, CSV or ZIP, up to 50 MB.'}
      onClose={onClose}
      busy={busy}
    >
      <form onSubmit={submit} noValidate className="space-y-4">
        {formError && (
          <div role="alert" className="flex items-start gap-2 rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{formError}</span>
          </div>
        )}

        {!isEdit && (
          <div>
            <div
              role="button"
              tabIndex={0}
              aria-label="Choose a file to upload"
              onClick={() => fileInput.current?.click()}
              onKeyDown={(e) => (e.key === 'Enter' || e.key === ' ') && fileInput.current?.click()}
              onDragOver={(e) => {
                e.preventDefault();
                setDragging(true);
              }}
              onDragLeave={() => setDragging(false)}
              onDrop={(e) => {
                e.preventDefault();
                setDragging(false);
                chooseFile(e.dataTransfer.files?.[0]);
              }}
              className={`flex cursor-pointer flex-col items-center gap-1 rounded-xl border-2 border-dashed px-4 py-6 text-center text-sm transition-colors ${
                dragging ? 'border-[var(--btn-primary)] bg-[var(--tag-bg)]' : 'border-[var(--border)]'
              }`}
            >
              <FileUp className="h-6 w-6 text-[var(--btn-primary)]" />
              {file ? (
                <span className="font-medium text-[var(--text)]">
                  {file.name} · {formatBytes(file.size)}
                </span>
              ) : (
                <span className="text-[var(--text-secondary)]">Drag a file here, or click to choose one</span>
              )}
            </div>
            <input
              ref={fileInput}
              type="file"
              accept={DOCUMENT_ACCEPT}
              className="sr-only"
              aria-label="File"
              onChange={(e) => chooseFile(e.target.files?.[0])}
            />
            {errors.file && (
              <p role="alert" className="mt-1 text-xs font-medium text-[var(--status-overdue-text)]">
                {errors.file}
              </p>
            )}
          </div>
        )}

        <FieldShell label="Title" required={isEdit} hint={isEdit ? undefined : 'Starts as the file name.'} error={errors.title} count={{ value: title.length, max: TITLE_MAX }}>
          {({ inputId, describedBy, invalid }) => (
            <input
              id={inputId}
              type="text"
              value={title}
              onChange={(e) => {
                setTitle(e.target.value);
                setTitleTouched(true);
              }}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>

        <FieldShell label="Project" hint="Choose one or type a new one, e.g. Internal policies." error={errors.project}>
          {({ inputId, describedBy, invalid }) => (
            <>
              <input
                id={inputId}
                type="text"
                list={projectListId}
                value={project}
                onChange={(e) => setProject(e.target.value)}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={fieldClass(invalid)}
              />
              <datalist id={projectListId}>
                {(projects.data ?? []).map((p) => (
                  <option key={p} value={p} />
                ))}
              </datalist>
            </>
          )}
        </FieldShell>

        <FieldShell label="Tags" hint="Separate with commas, e.g. policy, template." error={errors.tags}>
          {({ inputId, describedBy, invalid }) => (
            <input
              id={inputId}
              type="text"
              value={tagsText}
              onChange={(e) => setTagsText(e.target.value)}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>

        <FieldShell label="Description" error={errors.description} count={{ value: description.length, max: DESCRIPTION_MAX }}>
          {({ inputId, describedBy, invalid }) => (
            <textarea
              id={inputId}
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              aria-invalid={invalid}
              aria-describedby={describedBy}
              className={fieldClass(invalid)}
            />
          )}
        </FieldShell>

        <fieldset>
          <legend className="block text-sm font-semibold text-[var(--text)]">Who can see it</legend>
          <div className="mt-2 flex flex-col gap-2 sm:flex-row sm:gap-4">
            {([
              ['EVERYONE', 'Everyone'],
              ['ONLY_ME', 'Only me'],
            ] as const).map(([value, label]) => (
              <label key={value} className="flex items-center gap-2 text-sm text-[var(--text)]">
                <input type="radio" name="visibility" value={value} checked={visibility === value} onChange={() => setVisibility(value)} />
                {label}
              </label>
            ))}
          </div>
          <p className="mt-1 text-xs text-[var(--text-secondary)]">"Only me" documents are seen by you and Super Admins.</p>
        </fieldset>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            {isEdit ? 'Save' : 'Upload'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};

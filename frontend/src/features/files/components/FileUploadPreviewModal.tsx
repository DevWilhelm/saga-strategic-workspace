import React, { useEffect, useState, useMemo } from 'react';
import {
  FileText,
  FileImage,
  FileSpreadsheet,
  FileArchive,
  FileCode,
  File as GenericFile,
  Building2,
  User,
} from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { useAccounts, useAccountContacts } from '../../accounts/hooks/useAccounts';
import { useContactOptions } from '../../follow-ups/hooks/useFollowUps';

export function getFilePreviewMeta(fileName: string, contentType?: string) {
  const ext = fileName.split('.').pop()?.toLowerCase() || '';
  const type = (contentType || '').toLowerCase();

  if (ext === 'pdf' || type.includes('pdf')) {
    return {
      icon: FileText,
      bgColor: 'bg-rose-500/10 text-rose-500 dark:bg-rose-500/20',
      label: 'PDF Document',
    };
  }
  if (['png', 'jpg', 'jpeg', 'svg', 'webp', 'gif'].includes(ext) || type.includes('image')) {
    return {
      icon: FileImage,
      bgColor: 'bg-blue-500/10 text-blue-500 dark:bg-blue-500/20',
      label: 'Image File',
    };
  }
  if (['xlsx', 'xls', 'csv'].includes(ext) || type.includes('sheet') || type.includes('csv')) {
    return {
      icon: FileSpreadsheet,
      bgColor: 'bg-emerald-500/10 text-emerald-500 dark:bg-emerald-500/20',
      label: 'Spreadsheet',
    };
  }
  if (['zip', 'rar', 'tar', 'gz', '7z'].includes(ext) || type.includes('zip') || type.includes('compressed')) {
    return {
      icon: FileArchive,
      bgColor: 'bg-amber-500/10 text-amber-500 dark:bg-amber-500/20',
      label: 'Archive',
    };
  }
  if (['js', 'ts', 'jsx', 'tsx', 'html', 'css', 'json', 'xml'].includes(ext)) {
    return {
      icon: FileCode,
      bgColor: 'bg-purple-500/10 text-purple-500 dark:bg-purple-500/20',
      label: 'Source Code',
    };
  }
  if (['doc', 'docx', 'txt', 'rtf', 'md'].includes(ext) || type.includes('word') || type.includes('text')) {
    return {
      icon: FileText,
      bgColor: 'bg-sky-500/10 text-sky-500 dark:bg-sky-500/20',
      label: 'Document',
    };
  }
  return {
    icon: GenericFile,
    bgColor: 'bg-slate-500/10 text-slate-500 dark:text-slate-400 dark:bg-slate-500/20',
    label: 'File Asset',
  };
}

function formatBytes(bytes: number): string {
  if (bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  return `${(bytes / Math.pow(1024, i)).toFixed(1)} ${units[i]}`;
}

interface FileUploadPreviewModalProps {
  open: boolean;
  files: File[];
  isUploading: boolean;
  onClose: () => void;
  onConfirm: (files: File[], accountId?: string | null, contactId?: string | null) => Promise<void> | void;
}

export const FileUploadPreviewModal: React.FC<FileUploadPreviewModalProps> = ({
  open,
  files,
  isUploading,
  onClose,
  onConfirm,
}) => {
  const [selectedAccountId, setSelectedAccountId] = useState('');
  const [selectedContactId, setSelectedContactId] = useState('');

  // Fetch accounts for account selector
  const { data: accountsData, isLoading: isLoadingAccounts } = useAccounts({ size: 100 });
  const accounts = accountsData?.content || [];

  // When an account is selected, fetch its specific contacts
  const { data: accountContacts, isLoading: isLoadingAccountContacts } = useAccountContacts(selectedAccountId);

  // When no account is selected, fallback to all open contacts
  const { data: allContactOptions, isLoading: isLoadingAllContacts } = useContactOptions();

  // Reset selected contact if account changes and contact does not belong to that account
  useEffect(() => {
    if (selectedAccountId) {
      if (accountContacts && !accountContacts.some((c) => c.id === selectedContactId)) {
        setSelectedContactId('');
      }
    }
  }, [selectedAccountId, accountContacts, selectedContactId]);

  // Object URL for single image preview
  const singleImagePreviewUrl = useMemo(() => {
    if (
      files.length === 1 &&
      files[0].type.startsWith('image/') &&
      typeof URL.createObjectURL === 'function'
    ) {
      return URL.createObjectURL(files[0]);
    }
    return null;
  }, [files]);

  useEffect(() => {
    return () => {
      if (singleImagePreviewUrl && typeof URL.revokeObjectURL === 'function') {
        URL.revokeObjectURL(singleImagePreviewUrl);
      }
    };
  }, [singleImagePreviewUrl]);

  // Reset form when modal closes
  useEffect(() => {
    if (!open) {
      setSelectedAccountId('');
      setSelectedContactId('');
    }
  }, [open]);

  if (!open || files.length === 0) return null;

  const totalSize = files.reduce((acc, f) => acc + f.size, 0);

  const handleSave = (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    onConfirm(files, selectedAccountId || null, selectedContactId || null);
  };

  return (
    <Modal
      open={open}
      title={files.length === 1 ? 'Preview & Assign File' : `Preview & Assign ${files.length} Files`}
      description="Review your file details and optionally associate with an account and contact."
      onClose={onClose}
      busy={isUploading}
      footer={
        <div className="flex w-full items-center justify-end gap-2.5">
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={isUploading}
          >
            Cancel
          </Button>
          <Button
            type="button"
            onClick={() => handleSave()}
            loading={isUploading}
          >
            {isUploading ? 'Uploading & Saving...' : 'Save & Upload'}
          </Button>
        </div>
      }
    >
      <form id="file-preview-form" onSubmit={handleSave} className="space-y-5">
        {/* File Preview Card */}
        <div className="rounded-xl border border-[var(--border)] bg-[var(--background)] p-4">
          <div className="flex items-center justify-between pb-3 border-b border-[var(--border)] mb-3">
            <span className="text-xs font-semibold uppercase tracking-wider text-[var(--text-secondary)]">
              File Preview
            </span>
            <span className="text-xs font-medium text-[var(--text-secondary)]">
              {files.length === 1 ? formatBytes(files[0].size) : `${files.length} files (${formatBytes(totalSize)})`}
            </span>
          </div>

          {files.length === 1 ? (
            <div className="flex items-start gap-4">
              {singleImagePreviewUrl ? (
                <div className="relative h-20 w-20 shrink-0 overflow-hidden rounded-xl border border-[var(--border)] bg-[var(--surface)]">
                  <img
                    src={singleImagePreviewUrl}
                    alt={files[0].name}
                    className="h-full w-full object-cover"
                  />
                </div>
              ) : (
                (() => {
                  const meta = getFilePreviewMeta(files[0].name, files[0].type);
                  const Icon = meta.icon;
                  return (
                    <div
                      className={`flex h-16 w-16 shrink-0 items-center justify-center rounded-xl font-bold shadow-2xs ${meta.bgColor}`}
                    >
                      <Icon className="h-8 w-8" />
                    </div>
                  );
                })()
              )}

              <div className="min-w-0 flex-1 space-y-1">
                <p className="truncate text-sm font-semibold text-[var(--text)]" title={files[0].name}>
                  {files[0].name}
                </p>
                <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-secondary)]">
                  <span className="rounded-md bg-[var(--surface)] border border-[var(--border)] px-2 py-0.5 font-medium">
                    {getFilePreviewMeta(files[0].name, files[0].type).label}
                  </span>
                  <span>•</span>
                  <span>{formatBytes(files[0].size)}</span>
                  {files[0].type && (
                    <>
                      <span>•</span>
                      <span className="truncate max-w-[140px]">{files[0].type}</span>
                    </>
                  )}
                </div>
              </div>
            </div>
          ) : (
            <div className="max-h-48 overflow-y-auto space-y-2 pr-1">
              {files.map((file, idx) => {
                const meta = getFilePreviewMeta(file.name, file.type);
                const Icon = meta.icon;
                return (
                  <div
                    key={`${file.name}-${idx}`}
                    className="flex items-center gap-3 rounded-lg border border-[var(--border)] bg-[var(--surface)] p-2.5"
                  >
                    <div
                      className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-lg font-bold shadow-2xs ${meta.bgColor}`}
                    >
                      <Icon className="h-4 w-4" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-xs font-semibold text-[var(--text)]">
                        {file.name}
                      </p>
                      <p className="text-[11px] text-[var(--text-secondary)]">
                        {formatBytes(file.size)}
                      </p>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Association Fields */}
        <div className="space-y-4">
          {/* Account Picker */}
          <FieldShell
            label="Account"
            hint="Select an account to link this file asset"
          >
            {({ inputId, describedBy, invalid }) => (
              <div className="relative">
                <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3 text-[var(--text-secondary)]">
                  <Building2 className="h-4 w-4" />
                </div>
                <select
                  id={inputId}
                  aria-describedby={describedBy}
                  value={selectedAccountId}
                  onChange={(e) => setSelectedAccountId(e.target.value)}
                  disabled={isUploading || isLoadingAccounts}
                  className={`${fieldClass(invalid)} pl-9`}
                >
                  <option value="">-- No Account (General File Asset) --</option>
                  {accounts.map((acc) => (
                    <option key={acc.id} value={acc.id}>
                      {acc.name} {acc.country ? `(${acc.country})` : ''}
                    </option>
                  ))}
                </select>
              </div>
            )}
          </FieldShell>

          {/* Contact Picker */}
          <FieldShell
            label="Contact"
            hint={
              selectedAccountId
                ? 'Showing contacts belonging to the selected account'
                : 'Select an open contact person'
            }
          >
            {({ inputId, describedBy, invalid }) => (
              <div className="relative">
                <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3 text-[var(--text-secondary)]">
                  <User className="h-4 w-4" />
                </div>
                <select
                  id={inputId}
                  aria-describedby={describedBy}
                  value={selectedContactId}
                  onChange={(e) => setSelectedContactId(e.target.value)}
                  disabled={isUploading || (selectedAccountId ? isLoadingAccountContacts : isLoadingAllContacts)}
                  className={`${fieldClass(invalid)} pl-9`}
                >
                  <option value="">-- No Contact --</option>
                  {selectedAccountId ? (
                    (accountContacts || []).map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name} {c.targetRole ? `(${c.targetRole})` : ''}
                      </option>
                    ))
                  ) : (
                    (allContactOptions || []).map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name} {c.companyName ? `(${c.companyName})` : ''}
                      </option>
                    ))
                  )}
                </select>
              </div>
            )}
          </FieldShell>
        </div>
      </form>
    </Modal>
  );
};

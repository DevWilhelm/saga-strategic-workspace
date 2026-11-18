import React, { useState } from 'react';
import { X, Pencil, Loader2 } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import type { FileAsset } from '../../../types/file';

interface FileRenameModalProps {
  isOpen: boolean;
  file: FileAsset | null;
  isLoading: boolean;
  onClose: () => void;
  onSave: (id: string, newName: string) => void;
}

export const FileRenameModal: React.FC<FileRenameModalProps> = ({
  isOpen,
  file,
  isLoading,
  onClose,
  onSave,
}) => {
  const [prevFile, setPrevFile] = useState(file);
  const [fileName, setFileName] = useState(file?.fileName || '');
  const [error, setError] = useState<string | null>(null);

  if (file !== prevFile) {
    setPrevFile(file);
    setFileName(file?.fileName || '');
    setError(null);
  }

  if (!isOpen || !file) return null;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = fileName.trim();
    if (!trimmed) {
      setError('File name cannot be empty');
      return;
    }
    if (trimmed.includes('..')) {
      setError('Invalid file name');
      return;
    }
    setError(null);
    onSave(file.id, trimmed);
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="rename-file-dialog-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs animate-in fade-in duration-150"
    >
      <div
        className="w-full max-w-md rounded-2xl border border-[var(--border)] bg-[var(--surface)] p-6 shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between pb-4 border-b border-[var(--border)]">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-500/10 text-[var(--link)]">
              <Pencil className="h-5 w-5" />
            </div>
            <h2 id="rename-file-dialog-title" className="text-lg font-bold text-[var(--text)]">
              Rename File
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={isLoading}
            className="rounded-lg p-1.5 text-[var(--text-secondary)] hover:bg-[var(--table-header-bg)] hover:text-[var(--text)] transition cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label htmlFor="rename-input" className="block text-xs font-semibold text-[var(--text-secondary)] uppercase tracking-wider mb-1.5">
              File Name
            </label>
            <input
              id="rename-input"
              type="text"
              value={fileName}
              onChange={(e) => {
                setFileName(e.target.value);
                if (error) setError(null);
              }}
              autoFocus
              disabled={isLoading}
              className="w-full rounded-lg border border-[var(--border)] bg-[var(--background)] px-3.5 py-2 text-sm text-[var(--text)] outline-hidden focus:border-[var(--link)] focus:ring-1 focus:ring-[var(--link)] transition"
            />
            {error && <p className="mt-1.5 text-xs text-[var(--status-overdue-text)]">{error}</p>}
          </div>

          <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[var(--border)]">
            <Button
              type="button"
              variant="secondary"
              onClick={onClose}
              disabled={isLoading}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              disabled={isLoading || !fileName.trim()}
            >
              {isLoading && <Loader2 className="mr-1.5 h-4 w-4 animate-spin" />}
              Save Changes
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
};


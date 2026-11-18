import React, { useEffect, useState } from 'react';
import {
  AlertCircle,
  Building2,
  CheckCircle2,
  Download,
  Eye,
  File,
  FileArchive,
  FileCode,
  FileImage,
  FileSpreadsheet,
  FileText,
  Pencil,
  Search,
  Trash2,
  User,
  X,
} from 'lucide-react';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { FileUploadZone } from '../components/FileUploadZone';
import { FileRenameModal } from '../components/FileRenameModal';
import { FileUploadPreviewModal } from '../components/FileUploadPreviewModal';
import {
  useDeleteFile,
  useFiles,
  useRenameFile,
  useUploadFile,
  useUploadMultipleFiles,
} from '../hooks/useFiles';
import { useDebouncedValue } from '../../../hooks/useDebouncedValue';
import { useUserOptions } from '../../users/hooks/useUsers';
import {
  ASSOCIATION_FILTERS,
  EMPTY_FILE_FILTERS,
  MODIFIED_FILTERS,
  SIZE_FILTERS,
  hasFileFilters,
  toFileListParams,
  type FileFilterValues,
} from '../utils/fileFilters';
import { getApiErrorInfo } from '../../../api/errors';
import { filesApi } from '../../../api/filesApi';
import { downloadBlob } from '../../import-export/utils/downloadHelper';
import { toPageMeta } from '../../../types/common';
import type { FileAsset } from '../../../types/file';

const PAGE_SIZE = 10;

// Types the browser can show without running script. A blob: URL runs in this app's origin and
// loses the server's sandbox header, so anything else (HTML, SVG, XML...) is downloaded instead.
const SAFE_INLINE_TYPE = /^(application\/pdf|image\/(png|jpe?g|gif|webp|bmp)|text\/plain)$/i;

const filterSelectClass =
  'w-full cursor-pointer rounded-xl border border-[var(--border)] bg-[var(--background)] py-2 pl-3 pr-8 text-sm text-[var(--text)] outline-hidden transition focus:border-[var(--link)] focus:ring-1 focus:ring-[var(--link)]';

function getFileIcon(fileName: string, contentType?: string) {
  const ext = fileName.split('.').pop()?.toLowerCase() || '';
  const type = (contentType || '').toLowerCase();

  if (ext === 'pdf' || type.includes('pdf')) {
    return {
      icon: FileText,
      bgColor: 'bg-rose-500/10 text-rose-500 dark:bg-rose-500/20',
      label: 'PDF',
    };
  }
  if (['png', 'jpg', 'jpeg', 'svg', 'webp', 'gif'].includes(ext) || type.includes('image')) {
    return {
      icon: FileImage,
      bgColor: 'bg-blue-500/10 text-blue-500 dark:bg-blue-500/20',
      label: 'IMG',
    };
  }
  if (['xlsx', 'xls', 'csv'].includes(ext) || type.includes('sheet') || type.includes('csv')) {
    return {
      icon: FileSpreadsheet,
      bgColor: 'bg-emerald-500/10 text-emerald-500 dark:bg-emerald-500/20',
      label: 'XLS',
    };
  }
  if (['zip', 'rar', 'tar', 'gz', '7z'].includes(ext) || type.includes('zip') || type.includes('compressed')) {
    return {
      icon: FileArchive,
      bgColor: 'bg-amber-500/10 text-amber-500 dark:bg-amber-500/20',
      label: 'ZIP',
    };
  }
  if (['js', 'ts', 'jsx', 'tsx', 'html', 'css', 'json', 'xml'].includes(ext)) {
    return {
      icon: FileCode,
      bgColor: 'bg-purple-500/10 text-purple-500 dark:bg-purple-500/20',
      label: 'CODE',
    };
  }
  if (['doc', 'docx', 'txt', 'rtf', 'md'].includes(ext) || type.includes('word') || type.includes('text')) {
    return {
      icon: FileText,
      bgColor: 'bg-sky-500/10 text-sky-500 dark:bg-sky-500/20',
      label: 'DOC',
    };
  }

  return {
    icon: File,
    bgColor: 'bg-slate-500/10 text-slate-500 dark:text-slate-400 dark:bg-slate-500/20',
    label: 'FILE',
  };
}

function formatDate(dateStr?: string) {
  if (!dateStr) return '—';
  try {
    const d = new Date(dateStr);
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}/${m}/${day}`;
  } catch {
    return dateStr.substring(0, 10);
  }
}

export const FileListPage: React.FC = () => {
  const [search, setSearch] = useState('');
  const [filters, setFilters] = useState<FileFilterValues>(EMPTY_FILE_FILTERS);
  const [page, setPage] = useState(0);
  const [deleteTarget, setDeleteTarget] = useState<FileAsset | null>(null);
  const [renameTarget, setRenameTarget] = useState<FileAsset | null>(null);
  const [pendingFiles, setPendingFiles] = useState<File[]>([]);
  const [isPreviewModalOpen, setIsPreviewModalOpen] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [pageError, setPageError] = useState<string | null>(null);

  const debouncedSearch = useDebouncedValue(search);

  const { data, isLoading, isError, error, refetch } = useFiles({
    q: debouncedSearch,
    ...toFileListParams(filters),
    page,
    size: PAGE_SIZE,
  });
  const users = useUserOptions();
  const filtering = Boolean(search) || hasFileFilters(filters);

  const setFilter = (key: keyof FileFilterValues) => (e: React.ChangeEvent<HTMLSelectElement>) => {
    setFilters((prev) => ({ ...prev, [key]: e.target.value }));
    setPage(0);
  };

  const uploadSingleMutation = useUploadFile();
  const uploadMultipleMutation = useUploadMultipleFiles();
  const deleteMutation = useDeleteFile();
  const renameMutation = useRenameFile();

  const isUploading = uploadSingleMutation.isPending || uploadMultipleMutation.isPending;

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 4000);
    return () => clearTimeout(timer);
  }, [notice]);

  const handleDownload = async (f: FileAsset) => {
    setPageError(null);
    try {
      downloadBlob(await filesApi.getFileBlob(f.id, 'download'), f.fileName);
    } catch (err) {
      setPageError(getApiErrorInfo(err).message);
    }
  };

  const handleView = async (f: FileAsset) => {
    const type = (f.contentType || '').split(';')[0].trim().toLowerCase();
    if (!SAFE_INLINE_TYPE.test(type)) {
      await handleDownload(f);
      return;
    }
    setPageError(null);
    // Open the tab now, while the click still counts as a user action, or pop-up blockers stop it.
    const tab = window.open('', '_blank');
    if (tab) tab.opener = null;
    try {
      const blob = await filesApi.getFileBlob(f.id, 'view');
      const url = URL.createObjectURL(new Blob([blob], { type }));
      if (tab) {
        tab.location.href = url;
      } else {
        downloadBlob(blob, f.fileName);
      }
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch (err) {
      tab?.close();
      setPageError(getApiErrorInfo(err).message);
    }
  };

  const handleFilesSelected = (files: File[]) => {
    if (!files || files.length === 0) return;
    setPageError(null);
    setPendingFiles(files);
    setIsPreviewModalOpen(true);
  };

  const handleConfirmUpload = async (
    filesToUpload: File[],
    accountId?: string | null,
    contactId?: string | null
  ) => {
    setPageError(null);
    try {
      if (filesToUpload.length === 1) {
        const uploaded = await uploadSingleMutation.mutateAsync({
          file: filesToUpload[0],
          accountId,
          contactId,
        });
        setNotice(`File "${uploaded.fileName}" uploaded and assigned successfully.`);
      } else {
        const uploaded = await uploadMultipleMutation.mutateAsync({
          files: filesToUpload,
          accountId,
          contactId,
        });
        setNotice(`${uploaded.length} files uploaded and assigned successfully.`);
      }
      setIsPreviewModalOpen(false);
      setPendingFiles([]);
    } catch (err) {
      setPageError(getApiErrorInfo(err).message);
    }
  };

  const confirmDelete = () => {
    if (!deleteTarget) return;
    setPageError(null);
    deleteMutation.mutate(deleteTarget.id, {
      onSuccess: () => {
        setNotice(`File "${deleteTarget.fileName}" deleted.`);
        setDeleteTarget(null);
      },
      onError: (err) => {
        setPageError(getApiErrorInfo(err).message);
        setDeleteTarget(null);
      },
    });
  };

  const handleRenameSave = (id: string, newName: string) => {
    setPageError(null);
    renameMutation.mutate(
      { id, payload: { fileName: newName } },
      {
        onSuccess: (updated) => {
          setNotice(`File renamed to "${updated.fileName}".`);
          setRenameTarget(null);
        },
        onError: (err) => {
          setPageError(getApiErrorInfo(err).message);
        },
      }
    );
  };

  const columns: Column<FileAsset>[] = [
    {
      key: 'fileName',
      header: 'File Name',
      sortField: 'fileName',
      render: (f) => {
        const fileTypeMeta = getFileIcon(f.fileName, f.contentType);
        const IconComponent = fileTypeMeta.icon;

        return (
          <div className="flex items-center gap-3">
            <div
              className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl font-bold shadow-2xs ${fileTypeMeta.bgColor}`}
            >
              <IconComponent className="h-5 w-5" />
            </div>
            <div className="min-w-0">
              <span className="block truncate font-semibold text-[var(--text)] hover:text-[var(--link)] transition">
                {f.fileName}
              </span>
              <span className="block text-xs text-[var(--text-secondary)]">
                {f.formattedSize || '0 B'}
              </span>
            </div>
          </div>
        );
      },
    },
    {
      key: 'associatedTo',
      header: 'Associated To',
      render: (f) => {
        if (!f.accountName && !f.contactName) {
          return <span className="text-xs text-[var(--text-secondary)]">—</span>;
        }
        return (
          <div className="flex flex-col gap-1 items-start">
            {f.accountName && (
              <span className="inline-flex items-center gap-1 rounded-md bg-blue-500/10 px-2 py-0.5 text-xs font-medium text-[var(--link)] border border-blue-500/20">
                <Building2 className="h-3 w-3 shrink-0" />
                <span className="truncate max-w-[130px]" title={f.accountName}>
                  {f.accountName}
                </span>
              </span>
            )}
            {f.contactName && (
              <span className="inline-flex items-center gap-1 rounded-md bg-slate-500/10 px-2 py-0.5 text-xs font-medium text-[var(--text-secondary)] border border-[var(--border)]">
                <User className="h-3 w-3 shrink-0" />
                <span className="truncate max-w-[130px]" title={f.contactName}>
                  {f.contactName}
                </span>
              </span>
            )}
          </div>
        );
      },
    },
    {
      key: 'fileSize',
      header: 'File Size',
      sortField: 'fileSize',
      render: (f) => (
        <span className="text-sm font-medium text-[var(--text)]">
          {f.formattedSize || '—'}
        </span>
      ),
    },
    {
      key: 'updatedAt',
      header: 'Last Modified',
      sortField: 'updatedAt',
      render: (f) => (
        <span className="text-sm text-[var(--text-secondary)]">
          {formatDate(f.updatedAt || f.createdAt)}
        </span>
      ),
    },
    {
      key: 'uploadedBy',
      header: 'Uploaded By',
      sortField: 'uploadedBy',
      render: (f) => (
        <div className="flex items-center gap-2.5">
          {f.uploadedByAvatar ? (
            <img
              src={f.uploadedByAvatar}
              alt={f.uploadedBy || 'User'}
              className="h-8 w-8 rounded-full object-cover border border-[var(--border)]"
            />
          ) : (
            <div className="flex h-8 w-8 items-center justify-center rounded-full bg-blue-500/10 text-xs font-bold text-[var(--link)] border border-[var(--border)]">
              {(f.uploadedBy || 'U').charAt(0).toUpperCase()}
            </div>
          )}
          <div className="min-w-0">
            <span className="block truncate text-sm font-medium text-[var(--text)]">
              {f.uploadedBy || 'Unknown'}
            </span>
            {f.uploadedByEmail && (
              <span className="block truncate text-xs text-[var(--text-secondary)]">
                {f.uploadedByEmail}
              </span>
            )}
          </div>
        </div>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (f) => (
        <div className="flex justify-end gap-1.5 whitespace-nowrap">
          {/* View inline */}
          <button
            type="button"
            onClick={() => void handleView(f)}
            aria-label={`View ${f.fileName}`}
            title="Preview / View file"
            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--link)] transition hover:bg-[var(--table-header-bg)] cursor-pointer"
          >
            <Eye className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">View</span>
          </button>

          {/* Download attachment */}
          <button
            type="button"
            onClick={() => void handleDownload(f)}
            aria-label={`Download ${f.fileName}`}
            title="Download file"
            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-emerald-600 dark:text-emerald-400 transition hover:bg-[var(--table-header-bg)] cursor-pointer"
          >
            <Download className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">Download</span>
          </button>

          {/* Rename */}
          <button
            type="button"
            onClick={() => setRenameTarget(f)}
            aria-label={`Rename ${f.fileName}`}
            title="Rename file"
            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--text-secondary)] transition hover:bg-[var(--table-header-bg)] hover:text-[var(--text)] cursor-pointer"
          >
            <Pencil className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">Edit</span>
          </button>

          {/* Delete */}
          <button
            type="button"
            onClick={() => setDeleteTarget(f)}
            aria-label={`Delete ${f.fileName}`}
            title="Delete file"
            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-rose-600 dark:text-rose-400 transition hover:bg-[var(--table-header-bg)] cursor-pointer"
          >
            <Trash2 className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">Delete</span>
          </button>
        </div>
      ),
    },
  ];

  const pageMeta = data ? toPageMeta(data) : undefined;
  const totalFiles = data?.totalElements ?? 0;

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[var(--text)]">
            My Files &amp; Assets
          </h1>
          <p className="mt-0.5 text-sm text-[var(--text-secondary)]">
            Upload, manage, and explore project documents, spreadsheets, presentations, and team assets.
          </p>
        </div>
      </div>

      {/* Upload Drop Zone Area */}
      <FileUploadZone
        onFilesSelected={handleFilesSelected}
        isUploading={isUploading}
      />

      {/* Success Notification Banner */}
      {notice && (
        <div
          role="status"
          className="flex items-center justify-between rounded-xl bg-[var(--status-success-bg)] px-4 py-3 text-sm font-medium text-[var(--status-success-text)] shadow-xs animate-in fade-in"
        >
          <div className="flex items-center gap-2">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{notice}</span>
          </div>
          <button
            type="button"
            onClick={() => setNotice(null)}
            className="rounded p-0.5 text-[var(--status-success-text)] opacity-70 hover:opacity-100 cursor-pointer"
            aria-label="Dismiss notice"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Error Banner */}
      {pageError && (
        <div
          role="alert"
          className="flex items-center justify-between rounded-xl bg-[var(--status-overdue-bg)] px-4 py-3 text-sm font-medium text-[var(--status-overdue-text)] shadow-xs animate-in fade-in"
        >
          <div className="flex items-center gap-2">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{pageError}</span>
          </div>
          <button
            type="button"
            onClick={() => setPageError(null)}
            className="rounded p-0.5 text-[var(--status-overdue-text)] opacity-70 hover:opacity-100 cursor-pointer"
            aria-label="Dismiss error"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Table Section Header with Search and Count */}
      <div className="rounded-2xl border border-[var(--border)] bg-[var(--surface)] p-5 shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div>
            <div className="flex items-center gap-2.5">
              <h2 className="text-base font-bold text-[var(--text)]">Attached Files</h2>
              <span className="inline-flex items-center rounded-full bg-blue-500/10 px-2.5 py-0.5 text-xs font-semibold text-[var(--link)]">
                {totalFiles} Total
              </span>
            </div>
            <p className="text-xs text-[var(--text-secondary)] mt-0.5">
              Here you can explore your uploaded files and team assets.
            </p>
          </div>

          {/* Search Box */}
          <div className="relative w-full sm:w-80">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-secondary)] opacity-60" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search file, account, contact or uploader"
              aria-label="Search files"
              className="w-full rounded-xl border border-[var(--border)] bg-[var(--background)] py-2 pl-9 pr-3 text-sm text-[var(--text)] placeholder-[var(--text-secondary)]/60 outline-hidden transition focus:border-[var(--link)] focus:ring-1 focus:ring-[var(--link)]"
            />
          </div>
        </div>

        {/* Filters: one per column the search box can't cover */}
        <div className="flex flex-col gap-3 lg:flex-row lg:items-end">
          <div className="grid flex-1 grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <label className="space-y-1">
              <span className="text-xs font-semibold text-[var(--text-secondary)]">Associated to</span>
              <select value={filters.associatedTo} onChange={setFilter('associatedTo')} className={filterSelectClass}>
                <option value="">Any</option>
                {ASSOCIATION_FILTERS.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.label}
                  </option>
                ))}
              </select>
            </label>
            <label className="space-y-1">
              <span className="text-xs font-semibold text-[var(--text-secondary)]">Uploaded by</span>
              <select value={filters.uploadedBy} onChange={setFilter('uploadedBy')} className={filterSelectClass}>
                <option value="">Anyone</option>
                {(users.data ?? []).map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.name}
                  </option>
                ))}
              </select>
            </label>
            <label className="space-y-1">
              <span className="text-xs font-semibold text-[var(--text-secondary)]">File size</span>
              <select value={filters.size} onChange={setFilter('size')} className={filterSelectClass}>
                <option value="">Any size</option>
                {SIZE_FILTERS.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.label}
                  </option>
                ))}
              </select>
            </label>
            <label className="space-y-1">
              <span className="text-xs font-semibold text-[var(--text-secondary)]">Last modified</span>
              <select value={filters.modified} onChange={setFilter('modified')} className={filterSelectClass}>
                <option value="">Any time</option>
                {MODIFIED_FILTERS.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.label}
                  </option>
                ))}
              </select>
            </label>
          </div>
          {filtering && (
            <button
              type="button"
              onClick={() => {
                setSearch('');
                setFilters(EMPTY_FILE_FILTERS);
                setPage(0);
              }}
              className="inline-flex items-center gap-1 self-start rounded-md px-2 py-2 text-xs font-semibold text-[var(--link)] transition hover:bg-[var(--table-header-bg)] cursor-pointer lg:self-auto"
            >
              <X className="h-3.5 w-3.5" />
              Clear filters
            </button>
          )}
        </div>

        {/* Data Table */}
        <DataTable<FileAsset>
          columns={columns}
          rows={data?.content}
          rowKey={(f) => f.id}
          isLoading={isLoading}
          isError={isError}
          error={error}
          onRetry={refetch}
          emptyMessage={
            filtering
              ? 'No files match your search or filters.'
              : 'No files uploaded yet. Drag and drop files above to get started!'
          }
          meta={pageMeta}
          onPageChange={(p) => setPage(p - 1)}
          caption="Uploaded Files and Assets Directory"
        />
      </div>

      {/* Delete Confirmation Dialog */}
      <ConfirmDialog
        isOpen={Boolean(deleteTarget)}
        title="Delete File"
        message={`Are you sure you want to permanently delete "${deleteTarget?.fileName}"? This action cannot be undone.`}
        confirmLabel="Delete File"
        cancelLabel="Cancel"
        isDestructive
        isLoading={deleteMutation.isPending}
        onConfirm={confirmDelete}
        onClose={() => setDeleteTarget(null)}
      />

      {/* Rename File Modal */}
      <FileRenameModal
        isOpen={Boolean(renameTarget)}
        file={renameTarget}
        isLoading={renameMutation.isPending}
        onClose={() => setRenameTarget(null)}
        onSave={handleRenameSave}
      />

      {/* File Preview & Assignment Modal */}
      <FileUploadPreviewModal
        open={isPreviewModalOpen}
        files={pendingFiles}
        isUploading={isUploading}
        onClose={() => {
          if (!isUploading) {
            setIsPreviewModalOpen(false);
            setPendingFiles([]);
          }
        }}
        onConfirm={handleConfirmUpload}
      />
    </div>
  );
};

import React, { useEffect, useRef, useState } from 'react';
import {
  CheckCircle2,
  Download,
  Eye,
  File as FileIcon,
  FileArchive,
  FileImage,
  FileSpreadsheet,
  FileText,
  FolderSearch,
  Lock,
  Pencil,
  Presentation,
  RefreshCw,
  Search,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { getApiErrorInfo } from '../../../api/errors';
import { documentsApi } from '../../../api/documentsApi';
import { downloadBlob } from '../../import-export/utils/downloadHelper';
import { useAuth } from '../../../context/AuthContext';
import { formatISODate } from '../../../utils/dates';
import { toPageMeta } from '../../../types/common';
import {
  DOCUMENT_ACCEPT,
  DOCUMENT_FILE_TYPES,
  type CompanyDocument,
  type DocumentFileType,
  type DocumentSearch,
  type DocumentSort,
} from '../../../types/document';
import {
  useDeleteDocument,
  useDocumentProjects,
  useDocumentSearch,
  useDocumentStorage,
  useDocumentTags,
  useReplaceDocumentFile,
} from '../hooks/useDocuments';
import { DocumentFormDialog } from '../components/DocumentFormDialog';
import { FILE_TYPE_LABEL, formatBytes } from '../utils/documentFormat';

const PAGE_SIZE = 20;

const TYPE_ICON: Record<DocumentFileType, React.ComponentType<{ className?: string }>> = {
  PDF: FileText,
  WORD: FileText,
  EXCEL: FileSpreadsheet,
  POWERPOINT: Presentation,
  IMAGE: FileImage,
  TEXT: FileIcon,
  ZIP: FileArchive,
};

const selectClass =
  'rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-sm text-[var(--text)] w-full sm:w-auto';

/** Documents (SPEC.md, section 11): everyone's work files, searchable by everyone signed in. */
export const DocumentsPage: React.FC = () => {
  const { user } = useAuth();
  const isSuperAdmin = user?.role === 'SUPER_ADMIN';
  const [searchText, setSearchText] = useState('');
  const [filters, setFilters] = useState<DocumentSearch>({ page: 0, size: PAGE_SIZE, sort: 'createdAt,desc' });
  const [uploaderName, setUploaderName] = useState<string | null>(null);
  const results = useDocumentSearch(filters);
  const projects = useDocumentProjects();
  const tags = useDocumentTags();
  const storage = useDocumentStorage(isSuperAdmin);
  const replace = useReplaceDocumentFile();
  const remove = useDeleteDocument();

  const [uploadOpen, setUploadOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<CompanyDocument | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<CompanyDocument | null>(null);
  const [replaceTarget, setReplaceTarget] = useState<CompanyDocument | null>(null);
  const replaceInput = useRef<HTMLInputElement>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [pageError, setPageError] = useState<string | null>(null);

  // Search shortly after typing stops.
  useEffect(() => {
    const timer = setTimeout(() => setFilters((f) => (f.q === searchText ? f : { ...f, q: searchText, page: 0 })), 300);
    return () => clearTimeout(timer);
  }, [searchText]);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 6000);
    return () => clearTimeout(timer);
  }, [notice]);

  const setFilter = (patch: Partial<DocumentSearch>) => setFilters((f) => ({ ...f, ...patch, page: 0 }));
  const hasFilters = !!(filters.q || filters.project || filters.tag || filters.type || filters.uploadedBy || filters.mine);
  const clearAll = () => {
    setSearchText('');
    setUploaderName(null);
    setFilters({ page: 0, size: PAGE_SIZE, sort: filters.sort });
  };

  const handleDownload = async (d: CompanyDocument) => {
    setPageError(null);
    try {
      downloadBlob(await documentsApi.getBlob(d.id, 'download'), d.fileName);
    } catch (err) {
      setPageError(getApiErrorInfo(err).message);
    }
  };

  const handleView = async (d: CompanyDocument) => {
    if (!d.previewable) return handleDownload(d);
    setPageError(null);
    // Open the tab now, while the click still counts as a user action, or pop-up blockers stop it.
    const tab = window.open('', '_blank');
    if (tab) tab.opener = null;
    try {
      const blob = await documentsApi.getBlob(d.id, 'view');
      const url = URL.createObjectURL(new Blob([blob], { type: d.contentType }));
      if (tab) tab.location.href = url;
      else downloadBlob(blob, d.fileName);
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch (err) {
      tab?.close();
      setPageError(getApiErrorInfo(err).message);
    }
  };

  const startReplace = (d: CompanyDocument) => {
    setReplaceTarget(d);
    replaceInput.current?.click();
  };

  const columns: Column<CompanyDocument>[] = [
    {
      key: 'title',
      header: 'Document',
      render: (d) => {
        const Icon = TYPE_ICON[d.fileType];
        return (
          <div className="flex min-w-56 items-start gap-2.5">
            <Icon className="mt-0.5 h-5 w-5 shrink-0 text-[var(--btn-primary)]" />
            <div>
              <span className="font-medium text-[var(--text)]">{d.title}</span>
              {d.visibility === 'ONLY_ME' && (
                <span className="ml-2 inline-flex items-center gap-1 rounded-full bg-[var(--status-info-bg)] px-1.5 py-0.5 text-[10px] font-semibold text-[var(--status-info-text)]">
                  <Lock className="h-3 w-3" /> Only me
                </span>
              )}
              <span className="block text-xs text-[var(--text-secondary)]">
                {d.fileName} · {formatBytes(d.fileSize)}
              </span>
              {d.description && <span className="mt-0.5 block max-w-md text-xs text-[var(--text-secondary)]">{d.description}</span>}
            </div>
          </div>
        );
      },
    },
    {
      key: 'project',
      header: 'Project',
      render: (d) =>
        d.project ? (
          <button type="button" className="text-left text-sm text-[var(--link)] hover:underline" onClick={() => setFilter({ project: d.project! })}>
            {d.project}
          </button>
        ) : (
          <span className="text-xs text-[var(--text-secondary)]">—</span>
        ),
    },
    {
      key: 'tags',
      header: 'Tags',
      render: (d) => (
        <div className="flex max-w-48 flex-wrap gap-1">
          {d.tags.map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setFilter({ tag: t })}
              className="rounded-full bg-[var(--tag-bg)] px-2 py-0.5 text-[11px] font-medium text-[var(--tag-text)] hover:underline"
            >
              {t}
            </button>
          ))}
        </div>
      ),
    },
    {
      key: 'uploader',
      header: 'Uploaded by',
      render: (d) => (
        <span className="whitespace-nowrap text-xs">
          <button
            type="button"
            className="text-[var(--link)] hover:underline"
            onClick={() => {
              setUploaderName(d.uploadedByName);
              setFilter({ uploadedBy: d.uploadedById, mine: false });
            }}
          >
            {d.uploadedByName}
          </button>
          <span className="block text-[var(--text-secondary)]">
            {formatISODate(d.createdAt.slice(0, 10))}
            {d.fileUpdatedAt.slice(0, 16) !== d.createdAt.slice(0, 16) && ` · updated ${formatISODate(d.fileUpdatedAt.slice(0, 10))}`}
          </span>
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      align: 'right',
      render: (d) => (
        <div className="flex justify-end gap-1">
          {d.previewable && <Button variant="secondary" icon={Eye} onClick={() => handleView(d)} aria-label={`View ${d.title}`} />}
          <Button variant="secondary" icon={Download} onClick={() => handleDownload(d)} aria-label={`Download ${d.title}`} />
          {d.canEdit && (
            <>
              <Button variant="secondary" icon={Pencil} onClick={() => setEditTarget(d)} aria-label={`Edit ${d.title}`} />
              <Button variant="secondary" icon={RefreshCw} onClick={() => startReplace(d)} aria-label={`Replace the file of ${d.title}`} />
              <Button variant="secondary" icon={Trash2} onClick={() => setDeleteTarget(d)} aria-label={`Delete ${d.title}`} />
            </>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <FolderSearch className="h-5 w-5 text-[var(--btn-primary)]" />
            Documents
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Internal documentation, project documents and work files, for everyone to find.
            {isSuperAdmin && storage.data && (
              <span className="ml-1 font-medium text-[var(--text)]">
                {storage.data.documents} documents · {formatBytes(storage.data.totalBytes)} used.
              </span>
            )}
          </p>
        </div>
        <Button className="shrink-0 whitespace-nowrap" icon={Upload} onClick={() => setUploadOpen(true)}>
          Upload
        </Button>
      </div>

      <div className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-[var(--text-secondary)]" />
          <input
            type="search"
            value={searchText}
            onChange={(e) => setSearchText(e.target.value)}
            placeholder="Search title, file name, description, project, tags or uploader"
            aria-label="Search documents"
            className="w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] py-2 pl-9 pr-3 text-sm text-[var(--text)]"
          />
        </div>
        <div className="flex flex-col gap-2 sm:flex-row sm:flex-wrap sm:items-center">
          <select aria-label="Filter by project" value={filters.project ?? ''} onChange={(e) => setFilter({ project: e.target.value || undefined })} className={selectClass}>
            <option value="">All projects</option>
            {(projects.data ?? []).map((p) => (
              <option key={p} value={p}>
                {p}
              </option>
            ))}
          </select>
          <select aria-label="Filter by tag" value={filters.tag ?? ''} onChange={(e) => setFilter({ tag: e.target.value || undefined })} className={selectClass}>
            <option value="">All tags</option>
            {(tags.data ?? []).map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
          <select
            aria-label="Filter by file type"
            value={filters.type ?? ''}
            onChange={(e) => setFilter({ type: (e.target.value || undefined) as DocumentFileType | undefined })}
            className={selectClass}
          >
            <option value="">All file types</option>
            {DOCUMENT_FILE_TYPES.map((t) => (
              <option key={t} value={t}>
                {FILE_TYPE_LABEL[t]}
              </option>
            ))}
          </select>
          <select aria-label="Sort" value={filters.sort} onChange={(e) => setFilter({ sort: e.target.value as DocumentSort })} className={selectClass}>
            <option value="createdAt,desc">Newest first</option>
            <option value="createdAt,asc">Oldest first</option>
            <option value="title,asc">Title A–Z</option>
            <option value="size,desc">Largest first</option>
          </select>
          <label className="flex items-center gap-2 text-sm text-[var(--text)]">
            <input
              type="checkbox"
              checked={!!filters.mine}
              onChange={(e) => {
                setUploaderName(null);
                setFilter({ mine: e.target.checked || undefined, uploadedBy: undefined });
              }}
            />
            My documents
          </label>
          {uploaderName && filters.uploadedBy && (
            <span className="inline-flex items-center gap-1 rounded-full bg-[var(--tag-bg)] px-2.5 py-1 text-xs text-[var(--tag-text)]">
              Uploaded by {uploaderName}
              <button
                type="button"
                aria-label="Remove the uploader filter"
                onClick={() => {
                  setUploaderName(null);
                  setFilter({ uploadedBy: undefined });
                }}
              >
                <X className="h-3 w-3" />
              </button>
            </span>
          )}
          {hasFilters && (
            <Button variant="secondary" onClick={clearAll}>
              Clear filters
            </Button>
          )}
        </div>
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

      <DataTable
        caption="Documents"
        columns={columns}
        rows={results.data?.content}
        rowKey={(d) => d.id}
        isLoading={results.isLoading}
        isError={results.isError}
        error={results.error}
        onRetry={() => results.refetch()}
        emptyMessage={hasFilters ? 'No documents match your search.' : 'No documents yet. Upload the first one.'}
        meta={results.data ? toPageMeta(results.data) : undefined}
        onPageChange={(page) => setFilters((f) => ({ ...f, page: page - 1 }))}
      />

      <input
        ref={replaceInput}
        type="file"
        accept={DOCUMENT_ACCEPT}
        className="sr-only"
        aria-label="Replacement file"
        onChange={(e) => {
          const file = e.target.files?.[0];
          const target = replaceTarget;
          e.target.value = '';
          if (!file || !target) return;
          setPageError(null);
          replace.mutate(
            { id: target.id, file },
            {
              onSuccess: (d) => setNotice(`Replaced the file of "${d.title}" with ${d.fileName}.`),
              onError: (err) => setPageError(getApiErrorInfo(err).message),
            }
          );
        }}
      />

      {uploadOpen && (
        <DocumentFormDialog
          onClose={() => setUploadOpen(false)}
          onSaved={(message) => {
            setUploadOpen(false);
            setPageError(null);
            setNotice(message);
          }}
        />
      )}
      {editTarget && (
        <DocumentFormDialog
          document={editTarget}
          onClose={() => setEditTarget(null)}
          onSaved={(message) => {
            setEditTarget(null);
            setPageError(null);
            setNotice(message);
          }}
        />
      )}
      <ConfirmDialog
        isOpen={!!deleteTarget}
        title="Delete this document?"
        message={deleteTarget ? `"${deleteTarget.title}" (${deleteTarget.fileName}) will be deleted for everyone. This can't be undone.` : ''}
        confirmLabel="Delete"
        isDestructive
        isLoading={remove.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          const target = deleteTarget;
          remove.mutate(target.id, {
            onSuccess: () => {
              setDeleteTarget(null);
              setNotice(`Deleted "${target.title}".`);
            },
            onError: (err) => {
              setDeleteTarget(null);
              setPageError(getApiErrorInfo(err).message);
            },
          });
        }}
        onClose={() => setDeleteTarget(null)}
      />
    </div>
  );
};

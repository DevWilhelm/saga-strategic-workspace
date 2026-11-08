import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, CircleCheckBig, Clock, Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { Button } from '../../../components/common/Button';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { FollowUpDateBadge } from '../../accounts/components/FollowUpDateBadge';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { getApiErrorInfo } from '../../../api/errors';
import { MarkFollowUpDoneDialog } from '../../contacts/components/MarkFollowUpDoneDialog';
import { FollowUpFormModal } from '../components/FollowUpFormModal';
import { useDeleteFollowUp, useFollowUpCounts, useFollowUps, useMarkFollowUpDone } from '../hooks/useFollowUps';
import { useAuth } from '../../../context/AuthContext';
import { canManageFollowUp, usePermissions } from '../../../lib/permissions';
import { useDebouncedValue } from '../../../hooks/useDebouncedValue';
import { formatISODate } from '../../../utils/dates';
import { toPageMeta, type SortState } from '../../../types/common';
import type { MarkFollowUpDoneDTO } from '../../../types/contact';
import type { FollowUpCounts, FollowUpRecord, FollowUpState } from '../../../types/followUp';

const PAGE_SIZE = 10;

type Tab = FollowUpState | 'all';

// Colors from the CRM color code: overdue red, due today amber, next 7 days blue, done green.
const TABS: { id: Tab; label: string; activeClass: string; countClass: string }[] = [
  { id: 'all', label: 'All open', activeClass: 'border-[var(--btn-primary)] bg-[var(--tag-bg)] text-[var(--tag-text)]', countClass: 'bg-[var(--table-header-bg)] text-[var(--text-secondary)]' },
  { id: 'overdue', label: 'Overdue', activeClass: 'border-[var(--status-overdue-text)] bg-[var(--status-overdue-bg)] text-[var(--status-overdue-text)]', countClass: 'bg-[var(--status-overdue-bg)] text-[var(--status-overdue-text)]' },
  { id: 'today', label: 'Today', activeClass: 'border-[var(--status-warning-text)] bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]', countClass: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]' },
  { id: 'week', label: 'This week', activeClass: 'border-[var(--status-info-text)] bg-[var(--status-info-bg)] text-[var(--status-info-text)]', countClass: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]' },
  { id: 'upcoming', label: 'Later', activeClass: 'border-[var(--btn-primary)] bg-[var(--tag-bg)] text-[var(--tag-text)]', countClass: 'bg-[var(--table-header-bg)] text-[var(--text-secondary)]' },
  { id: 'done', label: 'Done', activeClass: 'border-[var(--status-success-text)] bg-[var(--status-success-bg)] text-[var(--status-success-text)]', countClass: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]' },
];

const EMPTY_MESSAGES: Record<Tab, string> = {
  all: 'No open follow-ups. Add one to plan the next contact with someone.',
  overdue: 'Nothing overdue. Nice work.',
  today: 'Nothing due today.',
  week: 'Nothing due in the next 7 days.',
  upcoming: 'Nothing planned beyond the next 7 days.',
  done: 'No completed follow-ups yet.',
};

type FormState = { mode: 'closed' } | { mode: 'create' } | { mode: 'edit'; followUp: FollowUpRecord };

export const FollowUpListPage: React.FC = () => {
  const { user } = useAuth();
  const { can } = usePermissions();
  const [tab, setTab] = useState<Tab>('all');
  const [scope, setScope] = useState<'me' | 'everyone'>('me');
  const [search, setSearch] = useState('');
  const [sort, setSort] = useState<SortState>({ field: 'dueDate', direction: 'asc' });
  const [page, setPage] = useState(0);
  const [form, setForm] = useState<FormState>({ mode: 'closed' });
  const [doneTarget, setDoneTarget] = useState<FollowUpRecord | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<FollowUpRecord | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [pageError, setPageError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<FollowUpRecord | null>(null);

  const ownerId = scope === 'me' ? 'me' : undefined;
  const debouncedSearch = useDebouncedValue(search);
  const { data, isLoading, isError, error, refetch, isFetching } = useFollowUps({
    q: debouncedSearch,
    state: tab === 'all' ? undefined : tab,
    ownerId,
    page,
    size: PAGE_SIZE,
    sort,
  });
  const counts = useFollowUpCounts(ownerId);
  const markDone = useMarkFollowUpDone();
  const deleteFollowUp = useDeleteFollowUp();

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 5000);
    return () => clearTimeout(timer);
  }, [notice]);

  // Same rule as the contact page: followup.manage, checked against the contact's owner.
  const canManage = (f: FollowUpRecord) =>
    canManageFollowUp({ ownerId: f.contactOwnerId, ownerManagerId: f.contactOwnerManagerId }, user);

  const confirmDelete = () => {
    if (!deleteTarget) return;
    const target = deleteTarget;
    setPageError(null);
    deleteFollowUp.mutate(target.id, {
      onSuccess: () => {
        setDeleteTarget(null);
        setNotice(`Follow-up "${target.action}" was deleted.`);
      },
      onError: (error) => {
        setDeleteTarget(null);
        setPageError(getApiErrorInfo(error).message);
      },
    });
  };

  const confirmDone = async (dto: MarkFollowUpDoneDTO) => {
    if (!doneTarget) return;
    const target = doneTarget;
    await markDone.mutateAsync({ id: target.id, input: dto });
    setDoneTarget(null);
    setNotice(
      dto.scheduleNext
        ? `Done: ${target.action}. Next follow-up with ${target.contactName} due ${formatISODate(dto.scheduleNext.dueDate)}.`
        : `Done: ${target.action}.`
    );
  };

  const columns: Column<FollowUpRecord>[] = [
    {
      key: 'dueDate',
      header: 'Due',
      sortField: 'dueDate',
      render: (f) =>
        f.isDone ? (
          <span className="text-xs text-[var(--text-secondary)] whitespace-nowrap">{formatISODate(f.dueDate)}</span>
        ) : (
          <FollowUpDateBadge dateStr={f.dueDate} />
        ),
    },
    {
      key: 'contact',
      header: 'Contact',
      sortField: 'contactName',
      render: (f) => (
        <div className="min-w-0">
          <Link to={`/contacts/${f.contactId}`} className="font-semibold text-[var(--link)] hover:underline">
            {f.contactName}
          </Link>
          {f.companyName && <p className="text-xs text-[var(--text-secondary)]">{f.companyName}</p>}
        </div>
      ),
    },
    {
      key: 'action',
      header: 'Next action',
      className: 'max-w-sm',
      render: (f) => (
        <div className="min-w-0">
          <p className="text-[var(--text)]">{f.action}</p>
          {f.isDone && f.resultNote ? (
            <p className="mt-0.5 line-clamp-2 text-xs text-[var(--status-success-text)]">Result: {f.resultNote}</p>
          ) : (
            f.descriptionRemark && (
              <p className="mt-0.5 line-clamp-2 text-xs text-[var(--text-secondary)]">{f.descriptionRemark}</p>
            )
          )}
        </div>
      ),
    },
    {
      key: 'owner',
      header: 'Owner',
      sortField: 'ownerName',
      render: (f) => <span className="whitespace-nowrap text-[var(--text)]">{f.ownerName}</span>,
    },
    {
      key: 'lastContacted',
      header: tab === 'done' ? 'Done on' : 'Last contacted',
      render: (f) => (
        <div className="whitespace-nowrap text-xs text-[var(--text-secondary)]">
          <p>{formatISODate(f.isDone ? f.doneDate : f.lastContactedDate)}</p>
          {!f.isDone && f.period && <p className="mt-0.5">Every {f.period} days</p>}
        </div>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (f) =>
        f.isDone ? (
          <div className="flex justify-end items-center gap-1.5 whitespace-nowrap">
            <span className="inline-flex items-center gap-1 text-xs font-semibold text-[var(--status-success-text)]">
              <CircleCheckBig className="h-3.5 w-3.5" />
              Done
            </span>
            {canManage(f) && (
              <button
                type="button"
                onClick={() => setDeleteTarget(f)}
                aria-label={`Delete ${f.action}`}
                className="inline-flex items-center p-1 rounded-md text-[var(--text-secondary)] hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/30 transition cursor-pointer"
                title="Delete follow-up"
              >
                <Trash2 className="h-3.5 w-3.5" />
              </button>
            )}
          </div>
        ) : canManage(f) ? (
          <div className="flex justify-end items-center gap-1.5 whitespace-nowrap">
            <button
              type="button"
              onClick={() => setDoneTarget(f)}
              aria-label={`Mark done: ${f.action}`}
              className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--btn-primary)] transition hover:bg-[var(--tag-bg)] cursor-pointer"
            >
              <CircleCheckBig className="h-3.5 w-3.5" />
              Mark done
            </button>
            <button
              type="button"
              onClick={() => setForm({ mode: 'edit', followUp: f })}
              aria-label={`Edit ${f.action}`}
              className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--link)] transition hover:bg-[var(--table-header-bg)] cursor-pointer"
            >
              <Pencil className="h-3.5 w-3.5" />
              Edit
            </button>
            <button
              type="button"
              onClick={() => setDeleteTarget(f)}
              aria-label={`Delete ${f.action}`}
              className="inline-flex items-center p-1 rounded-md text-[var(--text-secondary)] hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/30 transition cursor-pointer"
              title="Delete follow-up"
            >
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          </div>
        ) : (
          <span className="text-xs text-[var(--text-secondary)]">View only</span>
        ),
    },
  ];

  const countFor = (id: Tab) => (counts.data ? counts.data[id as keyof FollowUpCounts] : undefined);

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <Clock className="h-5 w-5 text-[var(--btn-primary)]" />
            Follow-ups
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Next contacts planned across all contacts, by due date. Mark one done to record the result and plan the next.
          </p>
        </div>
        {can('followup.manage') && (
          <Button icon={Plus} onClick={() => setForm({ mode: 'create' })} className="self-start sm:self-auto">
            Add follow-up
          </Button>
        )}
      </div>

      {notice && (
        <div
          role="status"
          className="flex items-center gap-2 rounded-lg bg-[var(--status-success-bg)] px-4 py-2.5 text-sm font-medium text-[var(--status-success-text)]"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          {notice}
        </div>
      )}

      <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5 shadow-xs">
        {/* Due-date tabs */}
        <div className="mb-4 flex flex-wrap gap-2" role="group" aria-label="Show follow-ups">
          {TABS.map((t) => {
            const active = tab === t.id;
            const count = countFor(t.id);
            return (
              <button
                key={t.id}
                type="button"
                aria-pressed={active}
                onClick={() => {
                  setTab(t.id);
                  setPage(0);
                }}
                className={`inline-flex items-center gap-2 rounded-lg border px-3 py-1.5 text-xs font-semibold transition cursor-pointer ${
                  active ? t.activeClass : 'border-[var(--border)] text-[var(--text)] hover:bg-[var(--background)]'
                }`}
              >
                {t.label}
                <span className={`min-w-5 rounded-full px-1.5 py-0.5 text-center text-[10px] font-bold tabular-nums ${t.countClass}`}>
                  {count ?? '–'}
                </span>
              </button>
            );
          })}
        </div>

        {/* Toolbar */}
        <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center">
          <div className="relative flex-1 sm:max-w-sm">
            <label htmlFor="follow-up-search" className="sr-only">
              Search follow-ups
            </label>
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[var(--text-secondary)]" />
            <input
              id="follow-up-search"
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search action, contact or company"
              className="w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] py-2 pr-3 pl-9 text-sm text-[var(--text)] shadow-xs placeholder:text-[var(--text-secondary)] placeholder:opacity-70 focus:border-[var(--btn-primary)] focus:outline-none focus:ring-2 focus:ring-[var(--tag-bg)]"
            />
          </div>
          <div>
            <label htmlFor="follow-up-scope" className="sr-only">
              Whose follow-ups
            </label>
            <select
              id="follow-up-scope"
              value={scope}
              onChange={(e) => {
                setScope(e.target.value as 'me' | 'everyone');
                setPage(0);
              }}
              className="w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] py-2 pr-8 pl-3 text-sm text-[var(--text)] shadow-xs focus:border-[var(--btn-primary)] focus:outline-none focus:ring-2 focus:ring-[var(--tag-bg)] sm:w-48 cursor-pointer"
            >
              <option value="me">My follow-ups</option>
              <option value="everyone">Everyone</option>
            </select>
          </div>
          {isFetching && !isLoading && (
            <span className="text-xs text-[var(--text-secondary)]" aria-live="polite">
              Updating…
            </span>
          )}
        </div>

        <DataTable
          caption="Follow-ups"
          columns={columns}
          rows={data?.content}
          rowKey={(f) => f.id}
          isLoading={isLoading}
          isError={isError}
          error={error}
          onRetry={() => refetch()}
          emptyMessage={debouncedSearch ? 'No follow-ups match your search. Try another word.' : EMPTY_MESSAGES[tab]}
          sort={sort}
          onSortChange={setSort}
          meta={data ? toPageMeta(data) : undefined}
          onPageChange={(displayPage) => setPage(displayPage - 1)}
        />
      </section>

      {pageError && (
        <div
          role="alert"
          className="flex items-start gap-2 rounded-lg bg-[var(--status-overdue-bg)] px-4 py-2.5 text-sm font-medium text-[var(--status-overdue-text)]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{pageError}</span>
        </div>
      )}

      <ConfirmDialog
        isOpen={!!deleteTarget}
        title="Delete follow-up?"
        message={`"${deleteTarget?.action}" will be permanently deleted. This can't be undone.`}
        confirmLabel="Delete Follow-up"
        isDestructive
        isLoading={deleteFollowUp.isPending}
        onConfirm={confirmDelete}
        onClose={() => setDeleteTarget(null)}
      />

      {form.mode !== 'closed' && (
        <FollowUpFormModal
          key={form.mode === 'edit' ? form.followUp.id : 'new'}
          followUp={form.mode === 'edit' ? form.followUp : null}
          onClose={() => setForm({ mode: 'closed' })}
          onSaved={(saved, contactName, mode) => {
            setForm({ mode: 'closed' });
            setNotice(
              mode === 'created'
                ? `Follow-up with ${contactName} added, due ${formatISODate(saved.dueDate)}.`
                : `Follow-up with ${contactName} updated.`
            );
          }}
        />
      )}

      {/* Bside's dialog from the contact page, so marking done works the same everywhere.
          Mounted per follow-up: it reads its default values when it first renders. */}
      {doneTarget && (
        <MarkFollowUpDoneDialog
          key={doneTarget.id}
          isOpen
          followUp={doneTarget}
          onClose={() => setDoneTarget(null)}
          onConfirm={confirmDone}
          isLoading={markDone.isPending}
        />
      )}

      {deleteTarget && (
        <ConfirmDialog
          isOpen
          title="Delete Follow-up"
          message={`Are you sure you want to delete "${deleteTarget.action}" for ${deleteTarget.contactName}? This cannot be undone.`}
          confirmLabel="Delete"
          isDestructive
          isLoading={deleteFollowUp.isPending}
          onConfirm={async () => {
            const actionName = deleteTarget.action;
            await deleteFollowUp.mutateAsync(deleteTarget.id);
            setNotice(`Follow-up "${actionName}" deleted.`);
            setDeleteTarget(null);
          }}
          onClose={() => setDeleteTarget(null)}
        />
      )}
    </div>
  );
};

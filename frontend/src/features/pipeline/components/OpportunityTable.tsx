import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Pencil, Trash2 } from 'lucide-react';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { StageBadge } from './StageBadge';
import { useOpportunities } from '../hooks/usePipeline';
import { faCommission, formatMoney } from '../utils/pipelineMath';
import { formatISODate } from '../../../utils/dates';
import { toPageMeta, type SortState } from '../../../types/common';
import {
  STAGE_LABELS,
  isOpenStage,
  stagesOf,
  type Opportunity,
  type OpportunityFilters,
  type OpportunityStage,
} from '../../../types/opportunity';

const PAGE_SIZE = 10;

interface OpportunityTableProps {
  filters: OpportunityFilters;
  canManage: (deal: Opportunity) => boolean;
  canDelete: (deal: Opportunity) => boolean;
  onEdit: (deal: Opportunity) => void;
  onDelete: (deal: Opportunity) => void;
}

// Every deal, paged and sortable, including Won/Lost deals of any age.
export const OpportunityTable: React.FC<OpportunityTableProps> = ({ filters, canManage, canDelete, onEdit, onDelete }) => {
  const pipeline = filters.pipeline ?? 'GENERAL';
  const [stage, setStage] = useState<OpportunityStage | ''>('');
  const [sort, setSort] = useState<SortState>({ field: 'expectedCloseDate', direction: 'asc' });
  const [page, setPage] = useState(0);
  const [prevFilters, setPrevFilters] = useState(filters);

  // Back to the first page whenever the page-level filters change.
  if (prevFilters !== filters) {
    setPrevFilters(filters);
    setPage(0);
  }

  const { data, isLoading, isError, error, refetch } = useOpportunities({
    ...filters,
    stage: stage || undefined,
    page,
    size: PAGE_SIZE,
    sort,
  });

  const columns: Column<Opportunity>[] = [
    {
      key: 'name',
      header: 'Deal',
      sortField: 'name',
      className: 'max-w-xs',
      render: (d) => (
        <div className="min-w-0">
          <p className="font-semibold text-[var(--text)]">{d.name}</p>
          <p className="text-xs text-[var(--text-secondary)]">
            <Link to={`/accounts/${d.accountId}`} className="text-[var(--link)] hover:underline">
              {d.accountName}
            </Link>
            {' · '}
            <Link to={`/contacts/${d.contactId}`} className="text-[var(--link)] hover:underline">
              {d.contactName}
            </Link>
          </p>
        </div>
      ),
    },
    {
      key: 'stage',
      header: 'Stage',
      render: (d) => (
        <div className="flex flex-col items-start gap-1">
          <StageBadge stage={d.stage} />
          {d.isStale && (
            <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-[var(--status-warning-text)]">
              <AlertTriangle className="h-3 w-3" />
              {d.daysInStage} days in stage
            </span>
          )}
        </div>
      ),
    },
    ...(pipeline === 'FA'
      ? []
      : [
          {
            key: 'service',
            header: 'Service',
            render: (d: Opportunity) => <span className="text-[var(--text)]">{d.businessLineName}</span>,
          },
        ]),
    {
      key: 'industry',
      header: 'Industry',
      render: (d) => <span className="text-[var(--text)]">{d.serviceName ?? '—'}</span>,
    },
    ...(pipeline === 'FA'
      ? ([
          {
            key: 'projectValue',
            header: 'Project value',
            align: 'right',
            render: (d) => <span className="whitespace-nowrap text-[var(--text)] tabular-nums">{d.projectValue != null ? formatMoney(d.projectValue) : '—'}</span>,
          },
          {
            key: 'fee',
            header: 'Fee',
            align: 'right',
            render: (d) => <span className="whitespace-nowrap text-[var(--text)] tabular-nums">{d.projectFee != null ? formatMoney(d.projectFee) : '—'}</span>,
          },
          {
            key: 'share',
            header: 'Share',
            align: 'right',
            render: (d) => <span className="text-[var(--text)] tabular-nums">{d.commissionPercent != null ? `${d.commissionPercent}%` : '—'}</span>,
          },
        ] as Column<Opportunity>[])
      : []),
    {
      key: 'value',
      header: pipeline === 'FA' ? 'Commission' : 'Value',
      sortField: 'value',
      align: 'right',
      render: (d) =>
        d.pipeline === 'FA' && faCommission(d.projectFee, d.commissionPercent) == null ? (
          <span className="whitespace-nowrap text-xs text-[var(--text-secondary)]">{isOpenStage(d.stage) ? 'Not priced yet' : 'None'}</span>
        ) : (
          <span className="whitespace-nowrap font-semibold text-[var(--text)] tabular-nums">{formatMoney(d.value)}</span>
        ),
    },
    {
      key: 'chance',
      header: 'Chance',
      align: 'right',
      render: (d) => <span className="text-[var(--text)] tabular-nums">{d.effectiveProbability}%</span>,
    },
    {
      key: 'close',
      header: 'Close date',
      sortField: 'expectedCloseDate',
      render: (d) => (
        <span className="whitespace-nowrap text-xs text-[var(--text-secondary)]">
          {isOpenStage(d.stage) ? (d.expectedCloseDate ? formatISODate(d.expectedCloseDate) : '—') : formatISODate(d.closedDate)}
        </span>
      ),
    },
    {
      key: 'owner',
      header: 'Owner',
      render: (d) => <span className="whitespace-nowrap text-[var(--text)]">{d.ownerName}</span>,
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (d) =>
        canManage(d) ? (
          <div className="flex justify-end gap-1.5 whitespace-nowrap">
            <button
              type="button"
              onClick={() => onEdit(d)}
              aria-label={`Edit ${d.name}`}
              className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--link)] transition hover:bg-[var(--table-header-bg)] cursor-pointer"
            >
              <Pencil className="h-3.5 w-3.5" />
              {isOpenStage(d.stage) ? 'Edit' : 'Details'}
            </button>
            {canDelete(d) && (
              <button
                type="button"
                onClick={() => onDelete(d)}
                aria-label={`Delete ${d.name}`}
                className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-[var(--status-overdue-text)] transition hover:bg-[var(--status-overdue-bg)] cursor-pointer"
              >
                <Trash2 className="h-3.5 w-3.5" />
                Delete
              </button>
            )}
          </div>
        ) : (
          <span className="text-xs text-[var(--text-secondary)]">View only</span>
        ),
    },
  ];

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-2">
        <label htmlFor="pipeline-stage-filter" className="text-xs font-semibold text-[var(--text-secondary)]">
          Stage
        </label>
        <select
          id="pipeline-stage-filter"
          value={stage}
          onChange={(e) => {
            setStage(e.target.value as OpportunityStage | '');
            setPage(0);
          }}
          className="rounded-lg border border-[var(--border)] bg-[var(--surface)] py-1.5 pr-8 pl-3 text-sm text-[var(--text)] shadow-xs focus:border-[var(--btn-primary)] focus:ring-2 focus:ring-[var(--tag-bg)] focus:outline-none cursor-pointer"
        >
          <option value="">All stages</option>
          {stagesOf(pipeline).map((s) => (
            <option key={s} value={s}>
              {STAGE_LABELS[s]}
            </option>
          ))}
        </select>
      </div>
      <DataTable
        caption="Pipeline deals"
        columns={columns}
        rows={data?.content}
        rowKey={(d) => d.id}
        isLoading={isLoading}
        isError={isError}
        error={error}
        onRetry={() => refetch()}
        emptyMessage="No deals match these filters."
        sort={sort}
        onSortChange={setSort}
        meta={data ? toPageMeta(data) : undefined}
        onPageChange={(displayPage) => setPage(displayPage - 1)}
      />
    </div>
  );
};

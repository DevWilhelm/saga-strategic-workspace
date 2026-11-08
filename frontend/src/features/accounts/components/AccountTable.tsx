import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowUpDown, ArrowUp, ArrowDown, Eye, Edit2, ChevronLeft, ChevronRight, Sparkles, Trash2 } from 'lucide-react';
import type { AccountListItem, AccountStage } from '../../../types/account';
import { TierBadge } from './TierBadge';
import { StatusBadge } from './StatusBadge';
import { BusinessLineDot } from './BusinessLineDot';
import { FollowUpDateBadge } from './FollowUpDateBadge';
import { usePermissions } from '../../../auth/permissions';

interface AccountTableProps {
  accounts: AccountListItem[];
  totalElements: number;
  page: number;
  size: number;
  sort?: string;
  activeStage?: AccountStage;
  onPageChange: (newPage: number) => void;
  onSizeChange: (newSize: number) => void;
  onSortChange: (newSort: string) => void;
  onMarkInterviewed?: (account: AccountListItem) => void;
  onDelete?: (account: AccountListItem) => void;
}

export const AccountTable: React.FC<AccountTableProps> = ({
  accounts,
  totalElements,
  page,
  size,
  sort = 'updatedDate,desc',
  onPageChange,
  onSizeChange,
  onSortChange,
  onMarkInterviewed,
  onDelete,
}) => {
  const { can } = usePermissions();
  const [currentField = 'updatedDate', currentDirection = 'desc'] = sort.split(',');

  const handleSort = (field: string) => {
    if (currentField === field) {
      const nextDir = currentDirection === 'asc' ? 'desc' : 'asc';
      onSortChange(`${field},${nextDir}`);
    } else {
      // Default: soonest first (asc) for nextFollowUpDate, newest first (desc) for updatedDate, asc for name/tier
      const defaultDir = field === 'updatedDate' ? 'desc' : 'asc';
      onSortChange(`${field},${defaultDir}`);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent, field: string) => {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      handleSort(field);
    }
  };

  const renderSortIcon = (field: string) => {
    const isActive = currentField === field;
    if (isActive) {
      return currentDirection === 'asc' ? (
        <ArrowUp className="w-3.5 h-3.5 ml-1 text-slate-700 dark:text-slate-200 shrink-0 inline" aria-hidden="true" />
      ) : (
        <ArrowDown className="w-3.5 h-3.5 ml-1 text-slate-700 dark:text-slate-200 shrink-0 inline" aria-hidden="true" />
      );
    }
    // Faint arrow on hover only for inactive sortable headers
    return (
      <ArrowUpDown
        className="w-3.5 h-3.5 ml-1 opacity-0 group-hover:opacity-40 transition-opacity text-slate-400 shrink-0 inline"
        aria-hidden="true"
      />
    );
  };

  // Pagination calculation
  const totalPages = Math.ceil(totalElements / size);
  const startItem = totalElements === 0 ? 0 : page * size + 1;
  const endItem = Math.min((page + 1) * size, totalElements);

  return (
    <div
      style={{
        backgroundColor: 'var(--surface)',
        borderColor: 'var(--border)',
      }}
      className="rounded-xl border shadow-xs overflow-hidden flex flex-col"
    >
      {/* Horizontal Scrollable Table Wrapper */}
      <div className="overflow-x-auto w-full">
        <table className={`w-full text-left text-sm border-collapse table-fixed ${can('account.delete') ? 'min-w-[1034px]' : 'min-w-[1002px]'}`}>
          {/* Explicit Column Width Definitions (Total: 1002px) */}
          <colgroup>
            <col style={{ width: '150px' }} />
            <col style={{ width: '130px' }} />
            <col style={{ width: '96px' }} />
            <col style={{ width: '52px' }} />
            <col style={{ width: '95px' }} />
            <col style={{ width: '105px' }} />
            <col style={{ width: '76px' }} />
            <col style={{ width: '100px' }} />
            <col style={{ width: '92px' }} />
            {/* Room for the Delete button, for those who get one. */}
            <col style={{ width: can('account.delete') ? '138px' : '106px' }} />
          </colgroup>

          <thead>
            <tr
              style={{
                backgroundColor: 'var(--table-header-bg)',
                color: 'var(--table-header-text)',
              }}
              className="border-b border-[var(--border)] text-xs font-semibold uppercase tracking-wider select-none"
            >
              <th
                scope="col"
                aria-sort={currentField === 'name' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('name')}
                onKeyDown={(e) => handleKeyDown(e, 'name')}
                className="py-3.5 px-3 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-700/50 transition-colors focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40"
              >
                <div className="flex items-center">
                  Account {renderSortIcon('name')}
                </div>
              </th>
              <th scope="col" className="py-3.5 px-3 text-left">Service</th>
              <th scope="col" className="py-3.5 px-2 text-center">Stage</th>
              <th
                scope="col"
                aria-sort={currentField === 'tier' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('tier')}
                onKeyDown={(e) => handleKeyDown(e, 'tier')}
                className="py-3.5 px-1 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-700/50 transition-colors text-center focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40"
              >
                <div className="flex items-center justify-center">
                  Tier {renderSortIcon('tier')}
                </div>
              </th>
              <th scope="col" className="py-3.5 px-2.5">Owner</th>
              <th scope="col" className="py-3.5 px-2.5">Country</th>
              <th scope="col" className="py-3.5 px-2 text-center">Status</th>
              <th
                scope="col"
                aria-sort={currentField === 'nextFollowUpDate' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('nextFollowUpDate')}
                onKeyDown={(e) => handleKeyDown(e, 'nextFollowUpDate')}
                className="py-3.5 px-2.5 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-700/50 transition-colors focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40 whitespace-nowrap"
              >
                <div className="flex items-center whitespace-nowrap">
                  Follow-Up {renderSortIcon('nextFollowUpDate')}
                </div>
              </th>
              <th
                scope="col"
                aria-sort={currentField === 'updatedDate' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('updatedDate')}
                onKeyDown={(e) => handleKeyDown(e, 'updatedDate')}
                className="py-3.5 px-2 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-700/50 transition-colors focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40 whitespace-nowrap"
              >
                <div className="flex items-center whitespace-nowrap">
                  Updated {renderSortIcon('updatedDate')}
                </div>
              </th>
              <th scope="col" className="py-3.5 px-1.5 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border)]">
            {accounts.map((acc) => (
              <tr
                key={acc.id}
                className="hover:bg-slate-50/75 dark:hover:bg-slate-800/40 transition-colors group"
                style={{ color: 'var(--text)' }}
              >
                {/* Account Name + Category */}
                <td className="py-3 px-3 overflow-hidden">
                  <div className="min-w-0">
                    <Link
                      to={`/accounts/${acc.id}`}
                      style={{ color: 'var(--link)' }}
                      className="font-semibold text-xs hover:underline block truncate"
                      title={acc.name}
                    >
                      {acc.name}
                    </Link>
                    <span
                      style={{ color: 'var(--text-secondary)' }}
                      className="text-[11px] mt-0.5 block truncate"
                      title={`${acc.categoryName}${acc.subCategoryName ? ` / ${acc.subCategoryName}` : ''}`}
                    >
                      {acc.categoryName} {acc.subCategoryName ? `/ ${acc.subCategoryName}` : ''}
                    </span>
                  </div>
                </td>

                {/* Line */}
                <td className="py-3 px-3 overflow-hidden">
                  <BusinessLineDot businessLine={acc.businessLine} />
                </td>

                {/* Stage Badge */}
                <td className="py-3 px-2 text-center whitespace-nowrap">
                  {acc.stage === 'PRELIMINARY' ? (
                    <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2 py-0.5 rounded-full bg-amber-50 text-amber-800 dark:bg-amber-950/40 dark:text-amber-300 border border-amber-200 dark:border-amber-800">
                      <span className="w-1.5 h-1.5 rounded-full bg-amber-500" />
                      Preliminary
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-800 dark:bg-indigo-950/40 dark:text-indigo-300 border border-indigo-200 dark:border-indigo-800">
                      <span className="w-1.5 h-1.5 rounded-full bg-indigo-500" />
                      Interviewed
                    </span>
                  )}
                </td>

                {/* Tier */}
                <td className="py-3 px-1 text-center whitespace-nowrap">
                  <TierBadge tier={acc.tier} />
                </td>

                {/* Owner */}
                <td className="py-3 px-2.5 overflow-hidden">
                  {acc.stage === 'PRELIMINARY' && (!acc.ownerName || acc.ownerName === 'Unassigned') ? (
                    <span style={{ color: 'var(--text-secondary)' }} className="text-xs font-normal block truncate">—</span>
                  ) : (
                    <span
                      style={{ color: 'var(--text)' }}
                      className="text-xs font-normal block truncate"
                      title={acc.ownerName}
                    >
                      {acc.ownerName}
                    </span>
                  )}
                </td>

                {/* Country */}
                <td className="py-3 px-2.5 overflow-hidden">
                  <span
                    style={{ color: 'var(--text-secondary)' }}
                    className="text-xs font-normal block truncate"
                    title={acc.country || undefined}
                  >
                    {acc.country || '—'}
                  </span>
                </td>

                {/* Status */}
                <td className="py-3 px-2 text-center whitespace-nowrap">
                  {acc.stage === 'PRELIMINARY' ? (
                    <span style={{ color: 'var(--text-secondary)' }} className="text-xs">—</span>
                  ) : (
                    <StatusBadge status={acc.status} />
                  )}
                </td>

                {/* Next Follow-Up */}
                <td className="py-3 px-2.5 whitespace-nowrap">
                  {acc.stage === 'PRELIMINARY' || !acc.nextFollowUpDate ? (
                    <span style={{ color: 'var(--text-secondary)' }} className="text-xs font-normal block">—</span>
                  ) : (
                    <FollowUpDateBadge dateStr={acc.nextFollowUpDate} />
                  )}
                </td>

                {/* Updated */}
                <td className="py-3 px-2 whitespace-nowrap overflow-hidden">
                  <span style={{ color: 'var(--text-secondary)' }} className="text-xs font-normal block truncate">
                    {acc.updatedDate}
                  </span>
                </td>

                {/* Actions */}
                <td className="py-3 px-1.5 text-right whitespace-nowrap">
                  <div className="inline-flex items-center justify-end gap-1">
                    {/* Slot 1: View Button */}
                    <Link
                      to={`/accounts/${acc.id}`}
                      style={{
                        backgroundColor: 'var(--btn-secondary-bg)',
                        borderColor: 'var(--btn-secondary-border)',
                        color: 'var(--link)',
                      }}
                      className="w-7 h-7 flex items-center justify-center rounded-md border hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors shrink-0"
                      title="View Details"
                      aria-label={`View details for ${acc.name}`}
                    >
                      <Eye className="w-3.5 h-3.5" />
                    </Link>

                    {/* Slot 2: Edit Button */}
                    {can('account.edit', { ownerId: acc.ownerId }) ? (
                      <Link
                        to={`/accounts/${acc.id}/edit`}
                        style={{
                          backgroundColor: 'var(--btn-secondary-bg)',
                          borderColor: 'var(--btn-secondary-border)',
                          color: 'var(--text-secondary)',
                        }}
                        className="w-7 h-7 flex items-center justify-center rounded-md border hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors shrink-0"
                        title="Edit Account"
                        aria-label={`Edit ${acc.name}`}
                      >
                        <Edit2 className="w-3.5 h-3.5" />
                      </Link>
                    ) : (
                      <div className="w-7 h-7 shrink-0" aria-hidden="true" />
                    )}

                    {/* Slot 3: Promote Button (Sparkles) for Preliminary, Empty for Interviewed */}
                    {acc.stage === 'PRELIMINARY' ? (
                      <button
                        type="button"
                        onClick={() => onMarkInterviewed?.(acc)}
                        aria-label={`Promote ${acc.name} to Interviewed`}
                        title="Mark as Interviewed"
                        style={{
                          backgroundColor: 'var(--btn-secondary-bg)',
                          borderColor: 'var(--btn-secondary-border)',
                          color: '#0d9488',
                        }}
                        className="w-7 h-7 flex items-center justify-center rounded-md border hover:bg-teal-50 dark:hover:bg-teal-950/40 transition-colors cursor-pointer shrink-0"
                      >
                        <Sparkles className="w-3.5 h-3.5 text-teal-600 dark:text-teal-400" />
                      </button>
                    ) : (
                      <div className="w-7 h-7 shrink-0" aria-hidden="true" />
                    )}

                    {/* Slot 4: Delete Button */}
                    {can('account.delete') && (
                      <button
                        type="button"
                        onClick={() => onDelete?.(acc)}
                        aria-label={`Delete ${acc.name}`}
                        title="Delete Account"
                        style={{
                          backgroundColor: 'var(--btn-secondary-bg)',
                          borderColor: 'var(--btn-secondary-border)',
                          color: 'var(--status-overdue-text)',
                        }}
                        className="w-7 h-7 flex items-center justify-center rounded-md border hover:bg-[var(--status-overdue-bg)] transition-colors cursor-pointer shrink-0"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Pagination Footer */}
      <div
        style={{
          backgroundColor: 'var(--surface)',
        }}
        className="border-t border-[var(--border)] px-4 py-3 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs sm:text-sm"
      >
        {/* Count string */}
        <div style={{ color: 'var(--text-secondary)' }}>
          Showing <span className="font-semibold text-slate-900 dark:text-slate-100">{startItem}-{endItem}</span> of{' '}
          <span className="font-semibold text-slate-900 dark:text-slate-100">{totalElements}</span>
        </div>

        {/* Page Size & Navigation Controls */}
        <div className="flex items-center gap-4">
          <div className="flex items-center gap-1.5">
            <span style={{ color: 'var(--text-secondary)' }}>Per page:</span>
            <select
              value={size}
              onChange={(e) => {
                onSizeChange(parseInt(e.target.value, 10));
                onPageChange(0);
              }}
              style={{
                borderColor: 'var(--border)',
                backgroundColor: 'var(--surface)',
                color: 'var(--text)',
              }}
              className="px-2 py-1 rounded border text-xs outline-none cursor-pointer"
            >
              <option value="10">10</option>
              <option value="20">20</option>
              <option value="50">50</option>
            </select>
          </div>

          <div className="flex items-center gap-1">
            <button
              type="button"
              disabled={page <= 0}
              onClick={() => onPageChange(page - 1)}
              style={{
                borderColor: 'var(--btn-secondary-border)',
                color: page <= 0 ? 'var(--text-secondary)' : 'var(--btn-secondary-text)',
              }}
              className="p-1.5 rounded-md border disabled:opacity-40 disabled:cursor-not-allowed hover:bg-slate-50 dark:hover:bg-slate-800 cursor-pointer"
              title="Previous Page"
            >
              <ChevronLeft className="w-4 h-4" />
            </button>

            <span style={{ color: 'var(--text-secondary)' }} className="px-2 font-medium">
              Page {page + 1} of {Math.max(1, totalPages)}
            </span>

            <button
              type="button"
              disabled={page >= totalPages - 1}
              onClick={() => onPageChange(page + 1)}
              style={{
                borderColor: 'var(--btn-secondary-border)',
                color: page >= totalPages - 1 ? 'var(--text-secondary)' : 'var(--btn-secondary-text)',
              }}
              className="p-1.5 rounded-md border disabled:opacity-40 disabled:cursor-not-allowed hover:bg-slate-50 dark:hover:bg-slate-800 cursor-pointer"
              title="Next Page"
            >
              <ChevronRight className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

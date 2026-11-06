import React from 'react';
import { ArrowUpDown, ArrowUp, ArrowDown, Edit2, Power, ChevronLeft, ChevronRight, Trash2 } from 'lucide-react';
import type { BusinessLineListItem } from '../types';
import { usePermissions } from '../../../lib/permissions';

interface BusinessLineTableProps {
  businessLines: BusinessLineListItem[];
  totalElements: number;
  page: number;
  size: number;
  sort?: string;
  onPageChange: (newPage: number) => void;
  onSizeChange: (newSize: number) => void;
  onSortChange: (newSort: string) => void;
  onEdit: (line: BusinessLineListItem) => void;
  onToggleStatus: (line: BusinessLineListItem) => void;
  onDelete: (line: BusinessLineListItem) => void;
}

export const BusinessLineTable: React.FC<BusinessLineTableProps> = ({
  businessLines,
  totalElements,
  page,
  size,
  sort = 'name,asc',
  onPageChange,
  onSizeChange,
  onSortChange,
  onEdit,
  onToggleStatus,
  onDelete,
}) => {
  const { can } = usePermissions();
  const canEdit = can('businessLine.edit');
  const canToggle = can('businessLine.toggleStatus');
  const canDelete = can('businessLine.delete');

  const [currentField = 'name', currentDirection = 'asc'] = sort.split(',');

  const handleSort = (field: string) => {
    if (currentField === field) {
      const nextDir = currentDirection === 'asc' ? 'desc' : 'asc';
      onSortChange(`${field},${nextDir}`);
    } else {
      const defaultDir = field === 'updatedDate' || field === 'accountCount' ? 'desc' : 'asc';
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
        <ArrowUp className="w-3.5 h-3.5 ml-1 text-slate-700 dark:text-slate-200 shrink-0" aria-hidden="true" />
      ) : (
        <ArrowDown className="w-3.5 h-3.5 ml-1 text-slate-700 dark:text-slate-200 shrink-0" aria-hidden="true" />
      );
    }
    return (
      <ArrowUpDown
        className="w-3.5 h-3.5 ml-1 opacity-0 group-hover:opacity-40 transition-opacity text-slate-400 shrink-0"
        aria-hidden="true"
      />
    );
  };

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
      <div className="overflow-x-auto">
        <table className="w-full text-left text-sm border-collapse min-w-[760px]">
          <thead>
            <tr
              style={{
                backgroundColor: 'var(--table-header-bg)',
                color: 'var(--table-header-text)',
                borderColor: 'var(--border)',
              }}
              className="border-b text-xs font-semibold uppercase tracking-wider select-none"
            >
              {/* Name (Sortable) */}
              <th
                scope="col"
                aria-sort={currentField === 'name' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('name')}
                onKeyDown={(e) => handleKeyDown(e, 'name')}
                className="py-3 px-4 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-800/50 transition-colors focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40"
              >
                <div className="flex items-center">
                  Name {renderSortIcon('name')}
                </div>
              </th>

              {/* Description (2 lines clamp with tooltip) */}
              <th scope="col" className="py-3 px-4 min-w-[220px]">
                Description
              </th>

              {/* Deal side */}
              <th scope="col" className="py-3 px-4 text-center">
                Deal Side
              </th>

              {/* Accounts (Sortable) */}
              <th
                scope="col"
                aria-sort={currentField === 'accountCount' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('accountCount')}
                onKeyDown={(e) => handleKeyDown(e, 'accountCount')}
                className="py-3 px-4 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-800/50 transition-colors text-center focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40"
              >
                <div className="flex items-center justify-center">
                  Accounts {renderSortIcon('accountCount')}
                </div>
              </th>

              {/* Status */}
              <th scope="col" className="py-3 px-4 text-center">
                Status
              </th>

              {/* Updated (Sortable) */}
              <th
                scope="col"
                aria-sort={currentField === 'updatedDate' ? (currentDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                tabIndex={0}
                onClick={() => handleSort('updatedDate')}
                onKeyDown={(e) => handleKeyDown(e, 'updatedDate')}
                className="py-3 px-4 cursor-pointer group hover:bg-slate-200/50 dark:hover:bg-slate-800/50 transition-colors focus:outline-none focus:ring-2 focus:ring-inset focus:ring-teal-500/40"
              >
                <div className="flex items-center">
                  Updated {renderSortIcon('updatedDate')}
                </div>
              </th>

              {/* Actions */}
              <th scope="col" className="py-3 px-4 text-right">
                Actions
              </th>
            </tr>
          </thead>

          <tbody className="divide-y" style={{ borderColor: 'var(--border)' }}>
            {businessLines.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-12 text-center text-sm" style={{ color: 'var(--text-secondary)' }}>
                  No services found matching the selected filters.
                </td>
              </tr>
            ) : (
              businessLines.map((line) => (
                <tr
                  key={line.id}
                  className="hover:bg-slate-50/75 dark:hover:bg-slate-800/75 transition-colors group"
                  style={{ color: 'var(--text)' }}
                >
                  {/* Name */}
                  <td className="py-3 px-4 font-semibold text-sm">
                    <span>{line.name}</span>
                  </td>

                  {/* Description (clamp 2 lines with title tooltip) */}
                  <td className="py-3 px-4 text-xs max-w-[280px]">
                    {line.description ? (
                      <p
                        className="line-clamp-2 leading-relaxed"
                        style={{ color: 'var(--text-secondary)' }}
                        title={line.description}
                      >
                        {line.description}
                      </p>
                    ) : (
                      <span style={{ color: 'var(--text-secondary)' }}>—</span>
                    )}
                  </td>

                  {/* Deal Side */}
                  <td className="py-3 px-4 text-center whitespace-nowrap">
                    {line.hasDealSide ? (
                      <span
                        style={{
                          backgroundColor: 'var(--status-info-bg)',
                          color: 'var(--status-info-text)',
                        }}
                        className="inline-flex items-center text-xs font-semibold px-2.5 py-0.5 rounded-full"
                      >
                        Buy side / Sell side
                      </span>
                    ) : (
                      <span style={{ color: 'var(--text-secondary)' }} className="text-sm font-medium">
                        —
                      </span>
                    )}
                  </td>

                  {/* Accounts count */}
                  <td className="py-3 px-4 text-center whitespace-nowrap font-medium text-sm">
                    {line.accountCount}
                  </td>

                  {/* Status Badge */}
                  <td className="py-3 px-4 text-center whitespace-nowrap">
                    <span
                      style={{
                        backgroundColor:
                          line.status === 'ACTIVE'
                            ? 'var(--status-success-bg)'
                            : 'var(--table-header-bg)',
                        color:
                          line.status === 'ACTIVE'
                            ? 'var(--status-success-text)'
                            : 'var(--table-header-text)',
                      }}
                      className="inline-flex text-[11px] font-bold px-2 py-0.5 rounded-md uppercase tracking-wider"
                    >
                      {line.status}
                    </span>
                  </td>

                  {/* Updated Date */}
                  <td className="py-3 px-4 whitespace-nowrap text-xs" style={{ color: 'var(--text-secondary)' }}>
                    {line.updatedDate}
                  </td>

                  {/* Actions */}
                  <td className="py-3 px-4 text-right whitespace-nowrap">
                    <div className="inline-flex items-center gap-1.5 justify-end">
                      {canEdit && (
                        <button
                          type="button"
                          onClick={() => onEdit(line)}
                          style={{
                            backgroundColor: 'var(--btn-secondary-bg)',
                            borderColor: 'var(--btn-secondary-border)',
                            color: 'var(--text-secondary)',
                          }}
                          className="p-1.5 rounded-md border hover:bg-slate-100 dark:hover:bg-slate-800 hover:text-slate-900 dark:hover:text-slate-200 transition-colors cursor-pointer"
                          title="Edit Service"
                          aria-label={`Edit ${line.name}`}
                        >
                          <Edit2 className="w-3.5 h-3.5" />
                        </button>
                      )}

                      {canToggle && (
                        <button
                          type="button"
                          onClick={() => onToggleStatus(line)}
                          style={{
                            backgroundColor: 'var(--btn-secondary-bg)',
                            borderColor: 'var(--btn-secondary-border)',
                            color:
                              line.status === 'ACTIVE'
                                ? 'var(--status-overdue-text)'
                                : 'var(--status-success-text)',
                          }}
                          className="p-1.5 rounded-md border hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
                          title={line.status === 'ACTIVE' ? 'Deactivate Service' : 'Activate Service'}
                          aria-label={`${line.status === 'ACTIVE' ? 'Deactivate' : 'Activate'} ${line.name}`}
                        >
                          <Power className="w-3.5 h-3.5" />
                        </button>
                      )}

                      {canDelete && (
                        <button
                          type="button"
                          onClick={() => onDelete(line)}
                          disabled={line.status === 'ACTIVE'}
                          style={{
                            backgroundColor: 'var(--btn-secondary-bg)',
                            borderColor: 'var(--btn-secondary-border)',
                            color: 'var(--status-overdue-text)',
                          }}
                          className="p-1.5 rounded-md border transition-colors cursor-pointer hover:bg-[var(--status-overdue-bg)] disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-transparent"
                          title={line.status === 'ACTIVE' ? 'Deactivate first to delete' : 'Delete Service'}
                          aria-label={`Delete ${line.name}`}
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination Footer */}
      <div
        style={{
          borderTopColor: 'var(--border)',
          color: 'var(--text-secondary)',
        }}
        className="border-t px-4 py-3 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs"
      >
        <div className="flex items-center gap-2">
          <span>
            Showing <span className="font-semibold text-slate-800 dark:text-slate-200">{startItem}</span> to{' '}
            <span className="font-semibold text-slate-800 dark:text-slate-200">{endItem}</span> of{' '}
            <span className="font-semibold text-slate-800 dark:text-slate-200">{totalElements}</span> lines
          </span>

          <span className="text-slate-300 mx-1">|</span>

          <div className="flex items-center gap-1.5">
            <span>Per page:</span>
            <select
              value={size}
              onChange={(e) => onSizeChange(Number(e.target.value))}
              style={{
                borderColor: 'var(--border)',
                backgroundColor: 'var(--surface)',
                color: 'var(--text)',
              }}
              className="px-2 py-0.5 rounded border text-xs cursor-pointer outline-none"
            >
              <option value={10}>10</option>
              <option value={20}>20</option>
              <option value={50}>50</option>
            </select>
          </div>
        </div>

        <div className="flex items-center gap-1.5">
          <button
            type="button"
            disabled={page <= 0}
            onClick={() => onPageChange(page - 1)}
            style={{
              backgroundColor: 'var(--btn-secondary-bg)',
              borderColor: 'var(--btn-secondary-border)',
              color: 'var(--btn-secondary-text)',
            }}
            className="p-1.5 rounded-md border hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
            aria-label="Previous Page"
          >
            <ChevronLeft className="w-4 h-4" />
          </button>

          <span className="px-2 font-medium">
            Page {totalPages === 0 ? 0 : page + 1} of {totalPages}
          </span>

          <button
            type="button"
            disabled={page >= totalPages - 1 || totalPages === 0}
            onClick={() => onPageChange(page + 1)}
            style={{
              backgroundColor: 'var(--btn-secondary-bg)',
              borderColor: 'var(--btn-secondary-border)',
              color: 'var(--btn-secondary-text)',
            }}
            className="p-1.5 rounded-md border hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
            aria-label="Next Page"
          >
            <ChevronRight className="w-4 h-4" />
          </button>
        </div>
      </div>
    </div>
  );
};

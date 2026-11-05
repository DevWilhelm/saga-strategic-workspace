import React, { useState, useEffect } from 'react';
import { Search, X, RotateCcw } from 'lucide-react';
import type { BusinessLineFilters } from '../types';

interface BusinessLineFiltersBarProps {
  filters: BusinessLineFilters;
  onFilterChange: (newFilters: Partial<BusinessLineFilters>) => void;
  onResetFilters: () => void;
}

export const BusinessLineFiltersBar: React.FC<BusinessLineFiltersBarProps> = ({
  filters,
  onFilterChange,
  onResetFilters,
}) => {
  const [searchTerm, setSearchTerm] = useState(filters.q || '');

  // Debounce search input (300ms)
  useEffect(() => {
    const timer = setTimeout(() => {
      if ((filters.q || '') !== searchTerm) {
        onFilterChange({ q: searchTerm || undefined, page: 0 });
      }
    }, 300);
    return () => clearTimeout(timer);
  }, [searchTerm, filters.q, onFilterChange]);

  const [prevFilterQ, setPrevFilterQ] = useState(filters.q || '');
  if ((filters.q || '') !== prevFilterQ) {
    setPrevFilterQ(filters.q || '');
    setSearchTerm(filters.q || '');
  }

  const hasActiveFilters = Boolean(filters.q) || Boolean(filters.status) || Boolean(filters.hasDealSide);

  return (
    <div
      style={{
        backgroundColor: 'var(--surface)',
        borderColor: 'var(--border)',
      }}
      className="p-4 rounded-xl border shadow-xs space-y-4"
    >
      <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
        {/* Search Input (Name & Description) */}
        <div className="relative flex-1 min-w-[240px]">
          <Search
            className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
            style={{ color: 'var(--text-secondary)' }}
          />
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Search by name or description..."
            style={{
              borderColor: 'var(--border)',
              backgroundColor: 'var(--background)',
              color: 'var(--text)',
            }}
            className="w-full pl-9 pr-8 py-2 text-sm rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20"
          />
          {searchTerm && (
            <button
              type="button"
              onClick={() => {
                setSearchTerm('');
                onFilterChange({ q: undefined, page: 0 });
              }}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 cursor-pointer"
              aria-label="Clear search"
            >
              <X className="w-4 h-4" />
            </button>
          )}
        </div>

        {/* Filter Dropdowns & Reset */}
        <div className="flex flex-wrap items-center gap-2">
          {/* Status Filter */}
          <select
            value={filters.status || ''}
            onChange={(e) => onFilterChange({ status: e.target.value || undefined, page: 0 })}
            style={{
              borderColor: 'var(--border)',
              backgroundColor: 'var(--surface)',
              color: 'var(--text)',
            }}
            className="text-xs sm:text-sm px-3 py-2 rounded-lg border cursor-pointer outline-none"
            aria-label="Filter by Status"
          >
            <option value="">All Statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>

          {/* Deal Side Filter */}
          <select
            value={filters.hasDealSide || ''}
            onChange={(e) => onFilterChange({ hasDealSide: e.target.value || undefined, page: 0 })}
            style={{
              borderColor: 'var(--border)',
              backgroundColor: 'var(--surface)',
              color: 'var(--text)',
            }}
            className="text-xs sm:text-sm px-3 py-2 rounded-lg border cursor-pointer outline-none"
            aria-label="Filter by Deal Side"
          >
            <option value="">All Deal Side</option>
            <option value="true">Enabled</option>
            <option value="false">Not enabled</option>
          </select>

          {/* Clear Filters Button */}
          {hasActiveFilters && (
            <button
              type="button"
              onClick={onResetFilters}
              style={{
                borderColor: 'var(--border)',
                color: 'var(--status-overdue-text)',
                backgroundColor: 'var(--surface)',
              }}
              className="inline-flex items-center gap-1 px-3 py-2 rounded-lg border text-xs sm:text-sm font-medium hover:bg-red-50 dark:hover:bg-red-950/40 cursor-pointer transition-colors"
              title="Reset all filters"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              <span>Clear</span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

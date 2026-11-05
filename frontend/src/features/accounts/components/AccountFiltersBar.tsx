import React, { useState, useEffect } from 'react';
import { Search, Filter, X, ChevronDown, ChevronUp, RotateCcw } from 'lucide-react';
import type { AccountFilters, AccountStage } from '../../../types/account';
import type { AccountLookups } from '../../../types/lookup';
import { useBusinessLineOptions } from '../../business-lines/hooks/useBusinessLineOptions';

interface AccountFiltersBarProps {
  filters: AccountFilters;
  lookups?: AccountLookups;
  onFilterChange: (newFilters: Partial<AccountFilters>) => void;
  onResetFilters: () => void;
}

export const AccountFiltersBar: React.FC<AccountFiltersBarProps> = ({
  filters,
  lookups,
  onFilterChange,
  onResetFilters,
}) => {
  const [searchTerm, setSearchTerm] = useState(filters.q || '');
  const [showMoreFilters, setShowMoreFilters] = useState(false);

  const isPreliminary = filters.stage === 'PRELIMINARY';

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

  // Dependent subcategories (strictly available only when a Category is selected)
  const availableSubCategories = filters.categoryId
    ? lookups?.subCategories.filter((s) => s.categoryId === filters.categoryId) || []
    : [];

  const { data: businessLineOptions = [] } = useBusinessLineOptions();
  const linesList = businessLineOptions.length > 0 ? businessLineOptions : (lookups?.businessLines || []);

  const currentSelectedLine = linesList.find(
    (l) => l.id === filters.businessLineId || l.id === filters.businessLine || l.name === filters.businessLine
  );

  const showDealSideFilter = currentSelectedLine
    ? currentSelectedLine.hasDealSide
    : linesList.some((l) => l.hasDealSide);

  // Active filter count (excluding page, size, sort, q)
  const activeFilterKeys = [
    'stage',
    'businessLineId',
    'businessLine',
    'tier',
    'ownerId',
    'categoryId',
    'subCategoryId',
    'serviceId',
    'dealSide',
    'country',
    'status',
  ] as const;

  // Secondary filter count (excluding primary row filters: q, stage, businessLineId, tier, ownerId, country, status)
  const secondaryFilterKeys = [
    'categoryId',
    'subCategoryId',
    'serviceId',
    'dealSide',
  ] as const;
  const activeSecondaryCount = secondaryFilterKeys.filter((k) => Boolean(filters[k])).length;

  const hasActiveFilters = activeFilterKeys.some((k) => Boolean(filters[k])) || Boolean(filters.q);

  const getOwnerName = (id?: string) => lookups?.owners.find((o) => o.id === id)?.name || id;
  const getCategoryName = (id?: string) => lookups?.categories.find((c) => c.id === id)?.name || id;
  const getSubCategoryName = (id?: string) => lookups?.subCategories.find((s) => s.id === id)?.name || id;
  const getServiceName = (id?: string) => lookups?.services.find((s) => s.id === id)?.name || id;

  return (
    <div
      style={{
        backgroundColor: 'var(--surface)',
        borderColor: 'var(--border)',
      }}
      className="p-4 rounded-xl border shadow-xs space-y-4"
    >
      {/* Row 1: Full-width search bar */}
      <div className="relative w-full">
        <Search
          className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
          style={{ color: 'var(--text-secondary)' }}
        />
        <input
          type="text"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
          placeholder={
            filters.stage === 'PRELIMINARY'
              ? 'Search preliminary accounts...'
              : filters.stage === 'INTERVIEWED'
              ? 'Search interviewed accounts...'
              : 'Search accounts by name, website, country...'
          }
          style={{
            borderColor: 'var(--border)',
            backgroundColor: 'var(--background)',
            color: 'var(--text)',
          }}
          className="w-full pl-9 pr-8 py-2 text-xs sm:text-sm rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20"
        />
        {searchTerm && (
          <button
            type="button"
            onClick={() => {
              setSearchTerm('');
              onFilterChange({ q: undefined, page: 0 });
            }}
            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
            aria-label="Clear search input"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Row 2: Quick Filter Selectors + More Filters Toggle + Reset */}
      <div className="flex flex-wrap items-center gap-2 w-full">
        {/* Stage Dropdown (All Stages, Preliminary Account, Interviewed Account) */}
        <select
          value={filters.stage || ''}
          onChange={(e) => {
            const newStage = (e.target.value as AccountStage) || undefined;
            if (newStage === 'PRELIMINARY') {
              onFilterChange({
                stage: newStage,
                ownerId: undefined,
                status: undefined,
                page: 0,
              });
            } else {
              onFilterChange({ stage: newStage, page: 0 });
            }
          }}
          style={{
            borderColor: filters.stage ? 'var(--btn-primary)' : 'var(--border)',
            backgroundColor: 'var(--surface)',
            color: 'var(--text)',
          }}
          className="text-xs sm:text-[13px] px-2 py-1.5 sm:py-2 rounded-lg border cursor-pointer outline-none font-normal flex-1 min-w-0"
          aria-label="Filter by Account Stage"
        >
          <option value="">All Stages</option>
          <option value="PRELIMINARY">Preliminary Account</option>
          <option value="INTERVIEWED">Interviewed Account</option>
        </select>

        {/* Business Line */}
        <select
          value={filters.businessLineId || filters.businessLine || ''}
          onChange={(e) => {
            const val = e.target.value || undefined;
            const selectedLine = linesList.find((l) => l.id === val || l.name === val);
            const clearDealSide = selectedLine ? !selectedLine.hasDealSide : false;
            onFilterChange({
              businessLineId: selectedLine ? selectedLine.id : undefined,
              businessLine: selectedLine ? selectedLine.id : undefined,
              dealSide: clearDealSide ? undefined : filters.dealSide,
              page: 0,
            });
          }}
          style={{
            borderColor: 'var(--border)',
            backgroundColor: 'var(--surface)',
            color: 'var(--text)',
          }}
          className="text-xs sm:text-[13px] px-2 py-1.5 sm:py-2 rounded-lg border cursor-pointer outline-none font-normal flex-1 min-w-0"
          aria-label="Filter by Service"
        >
          <option value="">All Services</option>
          {linesList.map((line) => (
            <option key={line.id} value={line.id}>
              {line.name}
            </option>
          ))}
        </select>

        {/* Tier */}
        <select
          value={filters.tier || ''}
          onChange={(e) => onFilterChange({ tier: e.target.value || undefined, page: 0 })}
          style={{
            borderColor: 'var(--border)',
            backgroundColor: 'var(--surface)',
            color: 'var(--text)',
          }}
          className="text-xs sm:text-[13px] px-2 py-1.5 sm:py-2 rounded-lg border cursor-pointer outline-none font-normal flex-1 min-w-0"
          aria-label="Filter by Tier"
        >
          <option value="">All Tiers</option>
          {lookups?.tiers.map((t) => (
            <option key={t} value={t}>
              {t.replace('_', ' ')}
            </option>
          ))}
        </select>

        {/* Owner / PIC */}
        <select
          value={filters.ownerId || ''}
          disabled={isPreliminary}
          onChange={(e) => onFilterChange({ ownerId: e.target.value || undefined, page: 0 })}
          style={{
            borderColor: 'var(--border)',
            backgroundColor: isPreliminary ? 'var(--background)' : 'var(--surface)',
            color: isPreliminary ? 'var(--text-secondary)' : 'var(--text)',
          }}
          className={`text-xs sm:text-[13px] px-2 py-1.5 sm:py-2 rounded-lg border outline-none font-normal flex-1 min-w-0 transition-opacity ${
            isPreliminary ? 'opacity-50 cursor-not-allowed' : 'cursor-pointer'
          }`}
          aria-label="Filter by PIC"
          title={isPreliminary ? 'PIC filter is not applicable for preliminary accounts' : undefined}
        >
          <option value="">All PICs</option>
          {lookups?.owners.map((owner) => (
            <option key={owner.id} value={owner.id}>
              {owner.name}
            </option>
          ))}
        </select>

        {/* Country */}
        <select
          value={filters.country || ''}
          onChange={(e) => onFilterChange({ country: e.target.value || undefined, page: 0 })}
          style={{
            borderColor: 'var(--border)',
            backgroundColor: 'var(--surface)',
            color: 'var(--text)',
          }}
          className="text-xs sm:text-[13px] px-2 py-1.5 sm:py-2 rounded-lg border cursor-pointer outline-none font-normal flex-1 min-w-0"
          aria-label="Filter by Country"
        >
          <option value="">All Countries</option>
          {lookups?.countries.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>

        {/* Status */}
        <select
          value={filters.status || ''}
          disabled={isPreliminary}
          onChange={(e) => onFilterChange({ status: e.target.value || undefined, page: 0 })}
          style={{
            borderColor: 'var(--border)',
            backgroundColor: isPreliminary ? 'var(--background)' : 'var(--surface)',
            color: isPreliminary ? 'var(--text-secondary)' : 'var(--text)',
          }}
          className={`text-xs sm:text-[13px] px-2 py-1.5 sm:py-2 rounded-lg border outline-none font-normal flex-1 min-w-0 transition-opacity ${
            isPreliminary ? 'opacity-50 cursor-not-allowed' : 'cursor-pointer'
          }`}
          aria-label="Filter by Status"
          title={isPreliminary ? 'Status filter is not applicable for preliminary accounts' : undefined}
        >
          <option value="">All Statuses</option>
          {lookups?.statuses ? (
            lookups.statuses.map((st) => (
              <option key={st} value={st}>
                {st}
              </option>
            ))
          ) : (
            <>
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </>
          )}
        </select>

        {/* More Filters Toggle */}
        <button
          type="button"
          onClick={() => setShowMoreFilters(!showMoreFilters)}
          style={{
            backgroundColor: showMoreFilters ? 'var(--tag-bg)' : 'var(--btn-secondary-bg)',
            borderColor: 'var(--btn-secondary-border)',
            color: showMoreFilters ? 'var(--tag-text)' : 'var(--btn-secondary-text)',
          }}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 sm:py-2 rounded-lg border text-xs sm:text-sm font-normal transition-colors cursor-pointer shrink-0"
        >
          <Filter className="w-3.5 h-3.5" />
          <span>More</span>
          {activeSecondaryCount > 0 && (
            <span className="ml-0.5 px-1.5 py-0.2 rounded-full text-xs font-semibold bg-teal-600 text-white">
              {activeSecondaryCount}
            </span>
          )}
          {showMoreFilters ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
        </button>

        {/* Clear Filters Button */}
        {hasActiveFilters && (
          <button
            type="button"
            onClick={() => {
              setSearchTerm('');
              onResetFilters();
            }}
            style={{
              borderColor: 'var(--border)',
              color: 'var(--status-overdue-text)',
              backgroundColor: 'var(--surface)',
            }}
            className="inline-flex items-center gap-1 px-2.5 py-1.5 sm:py-2 rounded-lg border text-xs sm:text-sm font-normal hover:bg-red-50 dark:hover:bg-red-950/20 cursor-pointer shrink-0"
            title="Clear all active filters"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Reset</span>
          </button>
        )}
      </div>

      {/* Expandable Advanced Filters Panel */}
      {showMoreFilters && (
        <div
          style={{
            backgroundColor: 'var(--background)',
            borderColor: 'var(--border)',
          }}
          className="p-4 rounded-lg border grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-3 pt-3"
        >
          {/* Category */}
          <div>
            <label style={{ color: 'var(--text-secondary)' }} className="block text-xs font-medium mb-1">
              Category
            </label>
            <select
              value={filters.categoryId || ''}
              onChange={(e) => {
                const newCat = e.target.value || undefined;
                onFilterChange({ categoryId: newCat, subCategoryId: undefined, page: 0 });
              }}
              style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface)', color: 'var(--text)' }}
              className="w-full text-xs px-2.5 py-1.5 rounded-md border outline-none cursor-pointer"
            >
              <option value="">All Categories</option>
              {lookups?.categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          {/* Sub-Category (Dependent on Category) */}
          <div>
            <label style={{ color: 'var(--text-secondary)' }} className="block text-xs font-medium mb-1">
              Sub-Category
            </label>
            <select
              value={filters.categoryId ? (filters.subCategoryId || '') : ''}
              disabled={!filters.categoryId}
              onChange={(e) => onFilterChange({ subCategoryId: e.target.value || undefined, page: 0 })}
              style={{
                borderColor: 'var(--border)',
                backgroundColor: !filters.categoryId ? 'var(--background)' : 'var(--surface)',
                color: !filters.categoryId ? 'var(--text-secondary)' : 'var(--text)',
              }}
              className={`w-full text-xs px-2.5 py-1.5 rounded-md border outline-none transition-opacity ${
                !filters.categoryId ? 'opacity-60 cursor-not-allowed' : 'cursor-pointer'
              }`}
              title={!filters.categoryId ? 'Select a category first' : undefined}
            >
              <option value="">
                {!filters.categoryId ? 'Select a category first' : 'All Sub-Categories'}
              </option>
              {availableSubCategories.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </div>

          {/* Service */}
          <div>
            <label style={{ color: 'var(--text-secondary)' }} className="block text-xs font-medium mb-1">
              Industry
            </label>
            <select
              value={filters.serviceId || ''}
              onChange={(e) => onFilterChange({ serviceId: e.target.value || undefined, page: 0 })}
              style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface)', color: 'var(--text)' }}
              className="w-full text-xs px-2.5 py-1.5 rounded-md border outline-none cursor-pointer"
            >
              <option value="">All Industries</option>
              {lookups?.services.map((srv) => (
                <option key={srv.id} value={srv.id}>
                  {srv.name}
                </option>
              ))}
            </select>
          </div>

          {/* Deal Side (conditional) */}
          {showDealSideFilter && (
            <div>
              <label style={{ color: 'var(--text-secondary)' }} className="block text-xs font-medium mb-1">
                Deal Side
              </label>
              <select
                value={filters.dealSide || ''}
                onChange={(e) => onFilterChange({ dealSide: e.target.value || undefined, page: 0 })}
                style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface)', color: 'var(--text)' }}
                className="w-full text-xs px-2.5 py-1.5 rounded-md border outline-none cursor-pointer"
              >
                <option value="">All Deal Sides</option>
                {lookups?.dealSides.map((ds) => (
                  <option key={ds} value={ds}>
                    {ds === 'BUY_SIDE' ? 'Buy-Side' : 'Sell-Side'}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>
      )}

      {/* Active Filter Chips */}
      {hasActiveFilters && (
        <div className="flex flex-wrap items-center gap-1.5 pt-1">
          <span style={{ color: 'var(--text-secondary)' }} className="text-xs font-medium mr-1">
            Active filters:
          </span>

          {filters.q && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Search: "{filters.q}"
              <button
                type="button"
                onClick={() => onFilterChange({ q: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.stage && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Stage: {filters.stage === 'PRELIMINARY' ? 'Preliminary Account' : 'Interviewed Account'}
              <button
                type="button"
                onClick={() => onFilterChange({ stage: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {(filters.businessLineId || filters.businessLine) && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Service: {currentSelectedLine ? currentSelectedLine.name : (filters.businessLineId || filters.businessLine)}
              <button
                type="button"
                onClick={() => onFilterChange({ businessLineId: undefined, businessLine: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.tier && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Tier: {filters.tier.replace('_', ' ')}
              <button
                type="button"
                onClick={() => onFilterChange({ tier: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.ownerId && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Owner: {getOwnerName(filters.ownerId)}
              <button
                type="button"
                onClick={() => onFilterChange({ ownerId: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.categoryId && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Category: {getCategoryName(filters.categoryId)}
              <button
                type="button"
                onClick={() => onFilterChange({ categoryId: undefined, subCategoryId: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.subCategoryId && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Sub-Category: {getSubCategoryName(filters.subCategoryId)}
              <button
                type="button"
                onClick={() => onFilterChange({ subCategoryId: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.serviceId && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Industry: {getServiceName(filters.serviceId)}
              <button
                type="button"
                onClick={() => onFilterChange({ serviceId: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.dealSide && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Side: {filters.dealSide === 'BUY_SIDE' ? 'Buy' : 'Sell'}
              <button
                type="button"
                onClick={() => onFilterChange({ dealSide: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.country && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Country: {filters.country}
              <button
                type="button"
                onClick={() => onFilterChange({ country: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}

          {filters.status && (
            <span
              style={{ backgroundColor: 'var(--table-header-bg)', color: 'var(--text)' }}
              className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border border-slate-200 dark:border-slate-700"
            >
              Status: {filters.status}
              <button
                type="button"
                onClick={() => onFilterChange({ status: undefined, page: 0 })}
                className="hover:text-red-600"
              >
                <X className="w-3 h-3" />
              </button>
            </span>
          )}
        </div>
      )}
    </div>
  );
};

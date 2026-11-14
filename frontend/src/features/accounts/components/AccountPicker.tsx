import React, { useEffect, useId, useRef, useState } from 'react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Building2, ChevronDown, Loader2, Search, X } from 'lucide-react';
import { accountsApi } from '../../../api/accountsApi';
import { useDebouncedValue } from '../../../hooks/useDebouncedValue';
import { accountKeys, useAccountDetail } from '../hooks/useAccounts';

export interface PickedAccount {
  id: string;
  name: string;
  country?: string | null;
}

interface AccountPickerProps {
  /** Selected account id, or '' for none. */
  value: string;
  onChange: (account: PickedAccount | null) => void;
  /** Name of the selected account when the caller already knows it, so no lookup is needed. */
  selectedName?: string | null;
  id?: string;
  /** id of a hint or error element describing the field (FormField passes this). */
  describedBy?: string;
  placeholder?: string;
  disabled?: boolean;
  invalid?: boolean;
  /** Show a clear button (filters). Forms that require a company leave it off. */
  clearable?: boolean;
  /** Smaller text and padding, for filter bars. */
  compact?: boolean;
  className?: string;
}

const RESULT_LIMIT = 20;

/**
 * Searches accounts on the server as the user types, so every account can be picked,
 * not just the first page. Replaces <select>s that only ever held 100 accounts.
 */
export const AccountPicker: React.FC<AccountPickerProps> = ({
  value,
  onChange,
  selectedName,
  id,
  describedBy,
  placeholder = 'Search company accounts…',
  disabled = false,
  invalid = false,
  clearable = false,
  compact = false,
  className = '',
}) => {
  const generatedId = useId();
  const inputId = id || `account-picker-${generatedId}`;
  const listboxId = `${inputId}-listbox`;
  const rootRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  const [isOpen, setIsOpen] = useState(false);
  const [search, setSearch] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);
  // The last account picked here, so its name shows without fetching the account again.
  const [picked, setPicked] = useState<PickedAccount | null>(null);
  const debouncedSearch = useDebouncedValue(search.trim(), 250);

  const filters = { q: debouncedSearch || undefined, size: RESULT_LIMIT, sort: 'name,asc', page: 0 };
  const { data, isFetching, isError } = useQuery({
    queryKey: [...accountKeys.lists(), 'picker', filters],
    queryFn: () => accountsApi.getAccounts(filters),
    enabled: isOpen,
    placeholderData: keepPreviousData,
    staleTime: 60 * 1000,
  });
  const results = data?.content ?? [];
  const hasMore = (data?.totalElements ?? 0) > results.length;

  // Show the selected account's name; fetch it only when neither the caller nor a pick here knows it.
  const knownName = selectedName || (picked && picked.id === value ? picked.name : undefined);
  const { data: selectedDetail } = useAccountDetail(value && !knownName ? value : '');
  const displayName = value ? knownName || selectedDetail?.name || '' : '';

  useEffect(() => {
    if (!isOpen) return;
    const handleClick = (e: MouseEvent) => {
      if (rootRef.current && !rootRef.current.contains(e.target as Node)) setIsOpen(false);
    };
    document.addEventListener('mousedown', handleClick);
    return () => document.removeEventListener('mousedown', handleClick);
  }, [isOpen]);

  const open = () => {
    if (disabled) return;
    setSearch('');
    setActiveIndex(0);
    setIsOpen(true);
  };

  const pick = (account: PickedAccount | null) => {
    setPicked(account);
    onChange(account);
    setIsOpen(false);
    setSearch('');
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (!isOpen && (e.key === 'ArrowDown' || e.key === 'Enter')) {
      e.preventDefault();
      open();
      return;
    }
    if (!isOpen) return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setActiveIndex((i) => Math.min(i + 1, Math.max(results.length - 1, 0)));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActiveIndex((i) => Math.max(i - 1, 0));
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const acc = results[activeIndex];
      if (acc) pick({ id: acc.id, name: acc.name, country: acc.country });
    } else if (e.key === 'Escape') {
      // Close only the list: don't let a surrounding dialog's Escape handler close the dialog too.
      e.preventDefault();
      e.stopPropagation();
      setIsOpen(false);
    }
  };

  const activeOptionId = isOpen && results[activeIndex] ? `${listboxId}-${results[activeIndex].id}` : undefined;

  return (
    <div ref={rootRef} className={`relative ${className}`}>
      <div
        style={{
          backgroundColor: 'var(--input-bg)',
          borderColor: invalid ? 'red' : 'var(--input-border)',
        }}
        className={`w-full flex items-center gap-2 ${compact ? 'px-2' : 'px-3'} rounded-lg border focus-within:ring-2 focus-within:ring-[var(--btn-primary)] ${
          disabled ? 'opacity-60' : ''
        }`}
      >
        {/* Filter bars are tight on space, so the compact picker skips the leading icon. */}
        {!compact &&
          (isOpen ? (
            <Search className="w-4 h-4 shrink-0 text-slate-400" aria-hidden="true" />
          ) : (
            <Building2 className="w-4 h-4 shrink-0 text-slate-400" aria-hidden="true" />
          ))}
        <input
          ref={inputRef}
          id={inputId}
          type="text"
          role="combobox"
          aria-expanded={isOpen}
          aria-controls={listboxId}
          aria-autocomplete="list"
          aria-activedescendant={activeOptionId}
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          autoComplete="off"
          disabled={disabled}
          placeholder={isOpen ? 'Type to search…' : placeholder}
          value={isOpen ? search : displayName}
          // Opens on click, typing or arrow keys, not on focus: dialogs focus their first field on open.
          onClick={() => !isOpen && open()}
          onBlur={(e) => {
            if (!rootRef.current?.contains(e.relatedTarget as Node | null)) setIsOpen(false);
          }}
          onChange={(e) => {
            setSearch(e.target.value);
            setActiveIndex(0);
            if (!isOpen) setIsOpen(true);
          }}
          onKeyDown={handleKeyDown}
          style={{ color: 'var(--text)' }}
          className={`flex-1 min-w-0 bg-transparent outline-hidden ${compact ? 'py-1.5 sm:py-2 text-xs sm:text-[13px]' : 'py-2 text-sm'}`}
        />
        {isOpen && isFetching && <Loader2 className="w-4 h-4 shrink-0 animate-spin text-slate-400" aria-hidden="true" />}
        {clearable && value && !isOpen ? (
          <button
            type="button"
            onClick={() => pick(null)}
            className="p-0.5 rounded hover:bg-slate-100 dark:hover:bg-slate-800"
            aria-label="Clear company"
          >
            <X className="w-3.5 h-3.5 text-slate-400" />
          </button>
        ) : (
          <ChevronDown className="w-3.5 h-3.5 shrink-0 text-slate-400" aria-hidden="true" />
        )}
      </div>

      {isOpen && (
        <div
          style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          className="absolute left-0 top-full mt-1 w-[max(100%,16rem)] max-w-[calc(100vw-2rem)] rounded-xl border shadow-lg z-40 overflow-hidden"
        >
          <ul id={listboxId} role="listbox" className="max-h-64 overflow-y-auto py-1 text-sm">
            {results.map((acc, index) => (
              <li
                key={acc.id}
                id={`${listboxId}-${acc.id}`}
                role="option"
                aria-selected={acc.id === value}
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => pick({ id: acc.id, name: acc.name, country: acc.country })}
                onMouseEnter={() => setActiveIndex(index)}
                style={{ color: 'var(--text)' }}
                className={`px-3.5 py-2 cursor-pointer flex items-center justify-between gap-3 ${
                  index === activeIndex ? 'bg-slate-100 dark:bg-slate-800' : ''
                }`}
              >
                <span className={`truncate ${acc.id === value ? 'font-semibold' : ''}`}>{acc.name}</span>
                <span className="shrink-0 text-xs text-slate-400">{acc.country || 'Global'}</span>
              </li>
            ))}
            {!isFetching && results.length === 0 && (
              <li className="px-3.5 py-3 text-xs text-slate-500" role="presentation">
                {isError ? 'Could not load accounts. Try again.' : debouncedSearch ? `No accounts match "${debouncedSearch}".` : 'No accounts yet.'}
              </li>
            )}
          </ul>
          {hasMore && (
            <div
              style={{ borderTopColor: 'var(--border)' }}
              className="px-3.5 py-1.5 border-t text-[11px] text-slate-400"
            >
              Showing the first {results.length} of {data?.totalElements}. Type to narrow the list.
            </div>
          )}
        </div>
      )}
    </div>
  );
};

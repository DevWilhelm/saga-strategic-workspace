import React, { useState, useRef, useEffect } from 'react';
import { Download, ChevronDown, FileSpreadsheet, FileText, Loader2 } from 'lucide-react';
import type { ContactFilterParams, ContactStage } from '../../../types/contact';
import { downloadBlob } from '../../import-export/utils/downloadHelper';
import { contactsApi } from '../../../api/contactsApi';
import { getApiErrorInfo } from '../../../api/errors';

interface ContactExportMenuProps {
  totalCount: number;
  stage?: ContactStage;
  filters?: ContactFilterParams;
  disabled?: boolean;
  /** Called with a success or error message after each export. */
  onFeedback?: (message: string) => void;
}

export const ContactExportMenu: React.FC<ContactExportMenuProps> = ({
  totalCount,
  stage,
  filters,
  disabled = false,
  onFeedback,
}) => {
  const [isOpen, setIsOpen] = useState(false);
  const [isExporting, setIsExporting] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  const stageLabel =
    stage === 'PRELIMINARY'
      ? 'Preliminary'
      : stage === 'INTERVIEWED'
      ? 'Interviewed'
      : 'All';

  // Close dropdown on click outside or escape
  useEffect(() => {
    if (!isOpen) return;
    const handleClickOutside = (e: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
        setIsOpen(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsOpen(false);
    };
    document.addEventListener('mousedown', handleClickOutside);
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen]);

  // The server builds the file from every contact matching the filters (up to its export limit),
  // so the download is never cut down to what fits in one page request.
  const handleExport = async (format: 'xlsx' | 'csv') => {
    try {
      setIsExporting(true);
      setIsOpen(false);
      const { blob, filename } = await contactsApi.exportContacts({ ...filters, stage: stage || filters?.stage }, format);
      downloadBlob(blob, filename);
      onFeedback?.(`Exported ${stage ? stageLabel.toLowerCase() + ' ' : ''}contacts as ${format.toUpperCase()}`);
    } catch (err: unknown) {
      console.error(`Failed to export contacts as ${format}:`, err);
      onFeedback?.(getApiErrorInfo(err).message || 'Failed to export contacts. Please try again.');
    } finally {
      setIsExporting(false);
    }
  };
  const handleExportXlsx = () => handleExport('xlsx');
  const handleExportCsv = () => handleExport('csv');

  return (
    <div className="relative inline-flex rounded-lg shadow-xs" ref={menuRef}>
      {/* Primary Excel Button */}
      <button
        type="button"
        disabled={disabled || isExporting}
        onClick={handleExportXlsx}
        style={{
          borderColor: 'var(--border)',
          backgroundColor: 'var(--surface)',
          color: 'var(--text)',
        }}
        className="inline-flex items-center gap-1.5 px-3 py-2 text-sm font-medium rounded-l-lg border hover:bg-slate-50 dark:hover:bg-slate-800 transition disabled:opacity-50 cursor-pointer shadow-2xs"
        title={`Export ${totalCount} matching ${stage ? stageLabel.toLowerCase() + ' ' : ''}contacts as Excel`}
      >
        {isExporting ? (
          <Loader2 className="w-4 h-4 animate-spin text-slate-500 dark:text-slate-400" />
        ) : (
          <Download className="w-4 h-4 text-slate-500 dark:text-slate-400" />
        )}
        <span>Export {stage ? `(${stageLabel})` : ''}</span>
      </button>

      {/* Split Chevron Dropdown */}
      <button
        type="button"
        disabled={disabled || isExporting}
        onClick={() => setIsOpen(!isOpen)}
        style={{
          borderColor: 'var(--border)',
          backgroundColor: 'var(--surface)',
          color: 'var(--text)',
        }}
        className="inline-flex items-center px-2 rounded-r-lg border-t border-b border-r hover:bg-slate-50 dark:hover:bg-slate-800 transition disabled:opacity-50 cursor-pointer shadow-2xs"
        aria-label="Export options"
        aria-expanded={isOpen}
      >
        <ChevronDown className="w-3.5 h-3.5 text-slate-500 dark:text-slate-400" />
      </button>

      {/* Dropdown Menu */}
      {isOpen && (
        <div
          style={{
            backgroundColor: 'var(--surface)',
            borderColor: 'var(--border)',
          }}
          className="absolute right-0 top-full mt-1.5 w-56 rounded-xl border shadow-lg py-1 z-30 animate-in fade-in zoom-in-95 duration-100 text-xs"
        >
          <div
            style={{ color: 'var(--text-secondary)', borderBottomColor: 'var(--border)' }}
            className="px-3.5 py-1.5 text-[11px] font-semibold border-b uppercase tracking-wider"
          >
            Export {stageLabel} Contacts ({totalCount})
          </div>

          <button
            type="button"
            onClick={handleExportXlsx}
            className="w-full text-left px-3.5 py-2 hover:bg-slate-100 dark:hover:bg-slate-800 transition flex items-center gap-2 cursor-pointer font-medium"
            style={{ color: 'var(--text)' }}
          >
            <FileSpreadsheet className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
            <div>
              <span className="block font-semibold">Excel Workbook (.xlsx)</span>
              <span className="text-[10px] text-slate-400">Formatted with headers</span>
            </div>
          </button>

          <button
            type="button"
            onClick={handleExportCsv}
            className="w-full text-left px-3.5 py-2 hover:bg-slate-100 dark:hover:bg-slate-800 transition flex items-center gap-2 cursor-pointer font-medium"
            style={{ color: 'var(--text)' }}
          >
            <FileText className="w-4 h-4 text-blue-600 dark:text-blue-400 shrink-0" />
            <div>
              <span className="block font-semibold">CSV Spreadsheet (.csv)</span>
              <span className="text-[10px] text-slate-400">UTF-8 with BOM</span>
            </div>
          </button>
        </div>
      )}
    </div>
  );
};

import React, { useState, useRef, useEffect } from 'react';
import { Download, ChevronDown, FileSpreadsheet, FileText, Loader2 } from 'lucide-react';
import type { ContactFilterParams, ContactListItem, ContactStage } from '../../../types/contact';
import { buildContactsCsv, buildContactsXlsx } from '../../import-export/utils/exportHelper';
import { downloadBlob, downloadArrayBuffer } from '../../import-export/utils/downloadHelper';
import { contactsApi } from '../../../api/contactsApi';

interface ContactExportMenuProps {
  contacts: ContactListItem[];
  totalCount: number;
  stage?: ContactStage;
  filters?: ContactFilterParams;
  disabled?: boolean;
}

export const ContactExportMenu: React.FC<ContactExportMenuProps> = ({
  contacts,
  totalCount,
  stage,
  filters,
  disabled = false,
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
  const stageSlug =
    stage === 'PRELIMINARY'
      ? 'preliminary-'
      : stage === 'INTERVIEWED'
      ? 'interviewed-'
      : '';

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

  // Fetch full dataset for export matching active filters and stage
  const fetchExportContacts = async (): Promise<ContactListItem[]> => {
    try {
      const activeStage = stage || filters?.stage;
      const res = await contactsApi.getContacts({
        ...filters,
        stage: activeStage,
        page: 0,
        size: 1000,
      });
      let list = res.content || [];
      if (activeStage) {
        list = list.filter((c) => c.stage === activeStage);
      }
      return list.length > 0 ? list : (activeStage ? contacts.filter((c) => c.stage === activeStage) : contacts);
    } catch (err) {
      console.error('Failed to fetch filtered contacts for export:', err);
      const activeStage = stage || filters?.stage;
      return activeStage ? contacts.filter((c) => c.stage === activeStage) : contacts;
    }
  };

  const handleExportXlsx = async () => {
    try {
      setIsExporting(true);
      setIsOpen(false);
      const dataToExport = await fetchExportContacts();
      const activeStage = stage || filters?.stage;
      const finalContacts = activeStage ? dataToExport.filter((c) => c.stage === activeStage) : dataToExport;
      const buffer = await buildContactsXlsx(finalContacts);
      const today = new Date().toISOString().split('T')[0];
      downloadArrayBuffer(
        buffer,
        `crm-${stageSlug}contacts-export-${today}.xlsx`,
        'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
      );
    } finally {
      setIsExporting(false);
    }
  };

  const handleExportCsv = async () => {
    try {
      setIsExporting(true);
      setIsOpen(false);
      const dataToExport = await fetchExportContacts();
      const activeStage = stage || filters?.stage;
      const finalContacts = activeStage ? dataToExport.filter((c) => c.stage === activeStage) : dataToExport;
      const csvStr = await buildContactsCsv(finalContacts);
      const today = new Date().toISOString().split('T')[0];
      const blob = new Blob([csvStr], { type: 'text/csv;charset=utf-8;' });
      downloadBlob(blob, `crm-${stageSlug}contacts-export-${today}.csv`);
    } finally {
      setIsExporting(false);
    }
  };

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

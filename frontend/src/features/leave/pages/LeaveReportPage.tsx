import React, { useState } from 'react';
import { BarChart3, Download } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { DataTable, type Column } from '../../../components/common/DataTable';
import { getApiErrorInfo } from '../../../api/errors';
import { leaveApi } from '../../../api/leaveApi';
import { downloadBlob } from '../../import-export/utils/downloadHelper';
import { formatISODate } from '../../../utils/dates';
import type { LeaveReportRow } from '../../../types/leave';
import { useLeaveReport } from '../hooks/useLeave';

const THIS_YEAR = new Date().getFullYear();
const n = (v: number | null | undefined) => (v === null || v === undefined ? '—' : String(Number(v)));

/** Per person for a year: entitlement, taken, waiting and left, for Personal and Annual Leave, plus sick days. */
export const LeaveReportPage: React.FC = () => {
  const [year, setYear] = useState(THIS_YEAR);
  const report = useLeaveReport(year);
  const [exporting, setExporting] = useState<'xlsx' | 'csv' | null>(null);
  const [error, setError] = useState<string | null>(null);

  const exportAs = async (format: 'xlsx' | 'csv') => {
    setExporting(format);
    setError(null);
    try {
      const { blob, filename } = await leaveApi.exportReport(year, format);
      downloadBlob(blob, filename);
    } catch (e) {
      setError(getApiErrorInfo(e).message);
    } finally {
      setExporting(null);
    }
  };

  const columns: Column<LeaveReportRow>[] = [
    {
      key: 'name',
      header: 'Person',
      render: (r) => (
        <span className="whitespace-nowrap">
          <span className="font-medium text-[var(--text)]">{r.name}</span>
          <span className="block text-xs text-[var(--text-secondary)]">
            {r.employmentType === 'INTERN' ? 'Intern' : r.employmentType === 'EMPLOYEE' ? 'Employee' : 'Details not set'}
            {r.startDate ? ` · since ${formatISODate(r.startDate)}` : ''}
          </span>
        </span>
      ),
    },
    { key: 'pTaken', header: 'Personal taken', align: 'right', render: (r) => `${n(r.personalTaken)} / ${n(r.personalEntitlement)}` },
    { key: 'pPending', header: 'Personal waiting', align: 'right', render: (r) => n(r.personalPending) },
    { key: 'pLeft', header: 'Personal left', align: 'right', render: (r) => <strong>{n(r.personalRemaining)}</strong> },
    {
      key: 'aTaken',
      header: 'Annual taken',
      align: 'right',
      render: (r) =>
        r.employmentType === 'INTERN'
          ? '—'
          : r.annualEntitlement
            ? `${n(r.annualTaken)} / ${n(r.annualEntitlement)}`
            : r.annualEligibleFrom
              ? `from ${formatISODate(r.annualEligibleFrom)}`
              : '—',
    },
    { key: 'aPending', header: 'Annual waiting', align: 'right', render: (r) => (r.annualEntitlement ? n(r.annualPending) : '—') },
    {
      key: 'aLeft',
      header: 'Annual left',
      align: 'right',
      render: (r) => (r.annualEntitlement ? <strong>{n(r.annualRemaining)}</strong> : '—'),
    },
    { key: 'sick', header: 'Sick days', align: 'right', render: (r) => n(r.sickTaken) },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <BarChart3 className="h-5 w-5 text-[var(--btn-primary)]" />
            Leave Report
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Leave per person for the year, in working days. Everyone active is listed.
          </p>
        </div>
        <div className="flex shrink-0 flex-wrap items-center gap-2">
          <label className="sr-only" htmlFor="report-year">
            Year
          </label>
          <select
            id="report-year"
            value={year}
            onChange={(e) => setYear(Number(e.target.value))}
            className="rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-sm text-[var(--text)]"
          >
            {[THIS_YEAR + 1, THIS_YEAR, THIS_YEAR - 1, THIS_YEAR - 2].map((y) => (
              <option key={y} value={y}>
                {y}
              </option>
            ))}
          </select>
          <Button variant="secondary" icon={Download} loading={exporting === 'xlsx'} onClick={() => exportAs('xlsx')}>
            Excel
          </Button>
          <Button variant="secondary" icon={Download} loading={exporting === 'csv'} onClick={() => exportAs('csv')}>
            CSV
          </Button>
        </div>
      </div>

      {error && (
        <div role="alert" className="rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]">
          {error}
        </div>
      )}

      <DataTable
        caption={`Leave report ${year}`}
        columns={columns}
        rows={report.data}
        rowKey={(r) => r.userId}
        isLoading={report.isLoading}
        isError={report.isError}
        error={report.error}
        onRetry={() => report.refetch()}
        emptyMessage="No active people to report on."
      />
    </div>
  );
};

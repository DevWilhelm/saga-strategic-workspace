import React from 'react';
import { AlertTriangle, Scale, Trophy, Wallet } from 'lucide-react';
import { formatMoney, formatThb } from '../utils/pipelineMath';
import { STALE_AFTER_DAYS, type PipelineSummary } from '../../../types/opportunity';

interface PipelineSummaryStripProps {
  summary: PipelineSummary | undefined;
  isLoading: boolean;
}

interface TileProps {
  icon: React.ComponentType<{ className?: string }>;
  label: string;
  value: string;
  detail: string;
  tone?: 'default' | 'warning';
}

const Tile: React.FC<TileProps> = ({ icon: Icon, label, value, detail, tone = 'default' }) => (
  <div
    className={`rounded-xl border p-4 shadow-xs ${
      tone === 'warning'
        ? 'border-[var(--status-warning-text)]/40 bg-[var(--status-warning-bg)]'
        : 'border-[var(--border)] bg-[var(--surface)]'
    }`}
  >
    <div className="flex items-center justify-between gap-2">
      <p className="text-[11px] font-semibold tracking-wider text-[var(--text-secondary)] uppercase">{label}</p>
      <Icon
        className={`h-4 w-4 shrink-0 ${tone === 'warning' ? 'text-[var(--status-warning-text)]' : 'text-[var(--btn-primary)]'}`}
      />
    </div>
    <p className="mt-2 text-2xl font-bold tracking-tight text-[var(--text)] tabular-nums">{value}</p>
    <p className="mt-1 text-xs text-[var(--text-secondary)]">{detail}</p>
  </div>
);

// Pipeline value, forecast, win rate and stale deals, in THB.
export const PipelineSummaryStrip: React.FC<PipelineSummaryStripProps> = ({ summary, isLoading }) => {
  if (isLoading || !summary) {
    return (
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4" aria-busy="true">
        {[0, 1, 2, 3].map((i) => (
          <div key={i} className="h-[106px] animate-pulse rounded-xl border border-[var(--border)] bg-[var(--surface)]" />
        ))}
      </div>
    );
  }

  const byCurrency = [
    summary.openValueByCurrency.THB ? formatMoney(summary.openValueByCurrency.THB, 'THB', true) : null,
    summary.openValueByCurrency.USD ? formatMoney(summary.openValueByCurrency.USD, 'USD', true) : null,
  ].filter(Boolean);

  return (
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      <Tile
        icon={Wallet}
        label="Open pipeline"
        value={formatThb(summary.pipelineValueThb, true)}
        detail={`${summary.openCount} open ${summary.openCount === 1 ? 'deal' : 'deals'}${
          byCurrency.length ? ` · ${byCurrency.join(' + ')}` : ''
        }`}
      />
      <Tile
        icon={Scale}
        label="Weighted forecast"
        value={formatThb(summary.weightedValueThb, true)}
        detail="Each open deal's value × its chance of winning"
      />
      <Tile
        icon={Trophy}
        label={`Win rate · ${summary.closedWithinDays} days`}
        value={summary.winRate == null ? '—' : `${summary.winRate}%`}
        detail={
          summary.wonCount + summary.lostCount === 0
            ? 'No deals won or lost yet'
            : `${summary.wonCount} won (${formatThb(summary.wonValueThb, true)}) · ${summary.lostCount} lost${
                summary.averageCycleDays != null ? ` · ${summary.averageCycleDays} days to win` : ''
              }`
        }
      />
      <Tile
        icon={AlertTriangle}
        label="Stale deals"
        value={String(summary.staleCount)}
        detail={`Open deals with no stage change in ${STALE_AFTER_DAYS}+ days`}
        tone={summary.staleCount > 0 ? 'warning' : 'default'}
      />
    </div>
  );
};

import React from 'react';
import { AlertTriangle, Scale, Trophy, Wallet } from 'lucide-react';
import { formatMoney } from '../utils/pipelineMath';
import { STALE_AFTER_DAYS, type PipelineKind, type PipelineSummary } from '../../../types/opportunity';

interface PipelineSummaryStripProps {
  summary: PipelineSummary | undefined;
  isLoading: boolean;
  pipeline?: PipelineKind;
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

// Pipeline value, forecast, win rate and stale deals, in USD.
export const PipelineSummaryStrip: React.FC<PipelineSummaryStripProps> = ({ summary, isLoading, pipeline = 'GENERAL' }) => {
  const isFa = pipeline === 'FA';
  if (isLoading || !summary) {
    return (
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4" aria-busy="true">
        {[0, 1, 2, 3].map((i) => (
          <div key={i} className="h-[106px] animate-pulse rounded-xl border border-[var(--border)] bg-[var(--surface)]" />
        ))}
      </div>
    );
  }

  return (
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      <Tile
        icon={Wallet}
        label={isFa ? 'Open commission' : 'Open pipeline'}
        value={formatMoney(summary.pipelineValue, true)}
        detail={`${summary.openCount} open ${summary.openCount === 1 ? 'deal' : 'deals'}${
          isFa && summary.unpricedCount > 0 ? ` · ${summary.unpricedCount} not priced yet` : ''
        }`}
      />
      <Tile
        icon={Scale}
        label="Weighted forecast"
        value={formatMoney(summary.weightedValue, true)}
        detail={
          isFa
            ? `Commission × chance of winning · ${formatMoney(summary.openProjectValue, true)} project value`
            : "Each open deal's value × its chance of winning"
        }
      />
      <Tile
        icon={Trophy}
        label={summary.closedWithinDays == null ? 'Win rate · all time' : `Win rate · ${summary.closedWithinDays} days`}
        value={summary.winRate == null ? '—' : `${summary.winRate}%`}
        detail={
          summary.wonCount + summary.lostCount === 0
            ? 'No deals won or lost yet'
            : `${summary.wonCount} won (${formatMoney(summary.wonValue, true)}) · ${summary.lostCount} lost${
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

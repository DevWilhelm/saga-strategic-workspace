import React, { useState } from 'react';
import { DRAG_TYPE, OpportunityCard } from './OpportunityCard';
import { STAGE_STYLES } from '../utils/stageStyles';
import { formatMoney } from '../utils/pipelineMath';
import {
  CLOSED_WINDOW_DAYS,
  STAGE_LABELS,
  isOpenStage,
  stageProbability,
  type Opportunity,
  type OpportunityStage,
  type PipelineColumn,
  type PipelineKind,
} from '../../../types/opportunity';

interface PipelineBoardProps {
  columns: PipelineColumn[];
  pipeline?: PipelineKind;
  canManage: (deal: Opportunity) => boolean;
  canReopen: boolean;
  canDelete: (deal: Opportunity) => boolean;
  onMove: (deal: Opportunity, stage: OpportunityStage) => void;
  onEdit: (deal: Opportunity) => void;
  onDelete: (deal: Opportunity) => void;
}

// One column per stage. Cards move by drag and drop, or with each card's
// "Move to" menu (keyboard and touch).
export const PipelineBoard: React.FC<PipelineBoardProps> = ({ columns, pipeline = 'GENERAL', canManage, canReopen, canDelete, onMove, onEdit, onDelete }) => {
  const isFa = pipeline === 'FA';
  const [dropTarget, setDropTarget] = useState<OpportunityStage | null>(null);
  const findDeal = (id: string) => columns.flatMap((c) => c.items).find((d) => d.id === id);

  return (
    <div className="-mx-1 overflow-x-auto pb-2">
      {/* The FA board has six columns, so it stays scrollable until there is room for them. */}
      <div className={`flex min-w-max gap-3 px-1 ${isFa ? '2xl:grid 2xl:min-w-0 2xl:grid-cols-6' : 'xl:grid xl:min-w-0 xl:grid-cols-5'}`}>
        {columns.map((column) => {
          const open = isOpenStage(column.stage);
          return (
            <section
              key={column.stage}
              role="region"
              aria-label={`${STAGE_LABELS[column.stage]}: ${column.count} ${column.count === 1 ? 'deal' : 'deals'}`}
              onDragOver={(e) => {
                if (!e.dataTransfer.types.includes(DRAG_TYPE)) return;
                e.preventDefault();
                setDropTarget(column.stage);
              }}
              onDragLeave={() => setDropTarget((current) => (current === column.stage ? null : current))}
              onDrop={(e) => {
                e.preventDefault();
                setDropTarget(null);
                const deal = findDeal(e.dataTransfer.getData(DRAG_TYPE));
                if (deal && deal.stage !== column.stage) onMove(deal, column.stage);
              }}
              className={`flex w-72 shrink-0 flex-col rounded-xl border border-t-4 bg-[var(--background)] ${isFa ? '2xl:w-auto' : 'xl:w-auto'} ${
                STAGE_STYLES[column.stage].accent
              } ${dropTarget === column.stage ? 'border-[var(--btn-primary)] ring-2 ring-[var(--tag-bg)]' : 'border-[var(--border)]'}`}
            >
              <header className="border-b border-[var(--border)] px-3 py-2.5">
                <div className="flex items-center justify-between gap-2">
                  <h2 className="text-sm font-bold text-[var(--text)]">
                    {STAGE_LABELS[column.stage]}
                    <span className="ml-1.5 text-xs font-semibold text-[var(--text-secondary)]">
                      {open ? `${stageProbability(pipeline, column.stage)}%` : ''}
                    </span>
                  </h2>
                  <span className="min-w-6 rounded-full bg-[var(--surface)] px-2 py-0.5 text-center text-xs font-bold text-[var(--text)] tabular-nums">
                    {column.count}
                  </span>
                </div>
                <p className="mt-0.5 text-xs text-[var(--text-secondary)] tabular-nums">
                  {isFa && open && column.count > 0 && column.value === 0 ? (
                    'Not priced yet'
                  ) : (
                    <>
                      {formatMoney(column.value, true)}
                      {open && column.count > 0 && ` · weighted ${formatMoney(column.weightedValue, true)}`}
                    </>
                  )}
                  {!open && ` · last ${CLOSED_WINDOW_DAYS} days`}
                </p>
              </header>
              <div className="flex flex-1 flex-col gap-2.5 p-2.5">
                {column.items.length === 0 ? (
                  <p className="rounded-lg border border-dashed border-[var(--border)] px-3 py-6 text-center text-xs text-[var(--text-secondary)]">
                    {open ? 'No deals in this stage.' : `Nothing ${column.stage === 'WON' ? 'won' : 'lost'} recently.`}
                  </p>
                ) : (
                  column.items.map((deal) => (
                    <OpportunityCard
                      key={deal.id}
                      deal={deal}
                      canManage={canManage(deal)}
                      canReopen={canReopen}
                      canDelete={canDelete(deal)}
                      onMove={onMove}
                      onEdit={onEdit}
                      onDelete={onDelete}
                    />
                  ))
                )}
                {column.count > column.items.length && (
                  <p className="text-center text-[11px] text-[var(--text-secondary)]">
                    Showing {column.items.length} of {column.count}. Use the list view to see all.
                  </p>
                )}
              </div>
            </section>
          );
        })}
      </div>
    </div>
  );
};

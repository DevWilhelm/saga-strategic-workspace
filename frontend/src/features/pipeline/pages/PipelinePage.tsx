import React, { useEffect, useMemo, useState } from 'react';
import { CheckCircle2, Columns3, List, Pencil, Plus, Search, TrendingUp } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { ErrorState } from '../../../components/common/WidgetState';
import { PipelineSummaryStrip } from '../components/PipelineSummaryStrip';
import { PipelineBoard } from '../components/PipelineBoard';
import { OpportunityTable } from '../components/OpportunityTable';
import { OpportunityFormModal } from '../components/OpportunityFormModal';
import { ChangeStageDialog } from '../components/ChangeStageDialog';
import { ExchangeRateDialog } from '../components/ExchangeRateDialog';
import { useChangeStage, useExchangeRate, usePipelineBoard, usePipelineSummary } from '../hooks/usePipeline';
import { useBusinessLineOptions } from '../../business-lines/hooks/useBusinessLineOptions';
import { useServiceOptions } from '../../services/hooks/useServices';
import { useAuth } from '../../../context/AuthContext';
import { canManageOpportunity, usePermissions } from '../../../lib/permissions';
import { useDebouncedValue } from '../../../hooks/useDebouncedValue';
import { getApiErrorInfo } from '../../../api/errors';
import { formatMoney } from '../utils/pipelineMath';
import {
  STAGE_LABELS,
  isOpenStage,
  type Opportunity,
  type OpportunityFilters,
  type OpportunityStage,
} from '../../../types/opportunity';

type View = 'board' | 'list';

const selectClass =
  'w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] py-2 pr-8 pl-3 text-sm text-[var(--text)] shadow-xs focus:border-[var(--btn-primary)] focus:outline-none focus:ring-2 focus:ring-[var(--tag-bg)] cursor-pointer';

type FormState = { mode: 'closed' } | { mode: 'create' } | { mode: 'edit'; deal: Opportunity };

export const PipelinePage: React.FC = () => {
  const { user, role } = useAuth();
  const { can } = usePermissions();
  const isAdmin = role === 'SUPER_ADMIN' || role === 'ADMIN';
  const [view, setView] = useState<View>('board');
  // Members start on their own deals; Admins on the whole pipeline. Until the
  // user picks, the default follows the role (which may load after first render).
  const [scopeChoice, setScope] = useState<'me' | 'everyone' | null>(null);
  const scope = scopeChoice ?? (isAdmin ? 'everyone' : 'me');
  const [search, setSearch] = useState('');
  const [businessLineId, setBusinessLineId] = useState('');
  const [serviceId, setServiceId] = useState('');
  const [form, setForm] = useState<FormState>({ mode: 'closed' });
  const [stageTarget, setStageTarget] = useState<{ deal: Opportunity; stage: OpportunityStage } | null>(null);
  const [rateOpen, setRateOpen] = useState(false);
  const [notice, setNotice] = useState<{ tone: 'success' | 'error'; text: string } | null>(null);

  const debouncedSearch = useDebouncedValue(search);
  const filters = useMemo<OpportunityFilters>(
    () => ({
      q: debouncedSearch || undefined,
      ownerId: scope === 'me' ? 'me' : undefined,
      businessLineId: businessLineId || undefined,
      serviceId: serviceId || undefined,
    }),
    [debouncedSearch, scope, businessLineId, serviceId]
  );

  const board = usePipelineBoard(filters);
  const summary = usePipelineSummary(filters);
  const rate = useExchangeRate();
  const businessLines = useBusinessLineOptions();
  const services = useServiceOptions();
  const changeStage = useChangeStage();

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 5000);
    return () => clearTimeout(timer);
  }, [notice]);

  const canManage = (deal: Opportunity) =>
    canManageOpportunity({ ownerId: deal.ownerId, ownerManagerId: deal.ownerManagerId }, user);

  // Open → open moves save straight away; Won, Lost and reopening ask first.
  const requestMove = (deal: Opportunity, stage: OpportunityStage) => {
    if (stage === deal.stage || !canManage(deal)) return;
    if (!isOpenStage(deal.stage) && !isAdmin) return;
    if (stage === 'WON' || stage === 'LOST' || !isOpenStage(deal.stage)) {
      setStageTarget({ deal, stage });
      return;
    }
    changeStage.mutate(
      { id: deal.id, input: { stage } },
      {
        onSuccess: (saved) => setNotice({ tone: 'success', text: `${saved.name} moved to ${STAGE_LABELS[stage]}.` }),
        onError: (error) => setNotice({ tone: 'error', text: getApiErrorInfo(error).message }),
      }
    );
  };

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text)]">
            <TrendingUp className="h-5 w-5 text-[var(--btn-primary)]" />
            Pipeline
          </h1>
          <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
            Deals from interviewed contacts, from Qualified to Won. Totals in THB.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 self-start sm:self-auto">
          {rate.data && (
            <span className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-xs text-[var(--text-secondary)]">
              <span className="tabular-nums">
                {formatMoney(1, 'USD')} = ฿{rate.data.usdToThb}
              </span>
              {can('pipeline.settings') && (
                <button
                  type="button"
                  onClick={() => setRateOpen(true)}
                  aria-label="Change the USD to THB rate"
                  className="rounded p-0.5 text-[var(--link)] hover:bg-[var(--table-header-bg)] cursor-pointer"
                >
                  <Pencil className="h-3.5 w-3.5" />
                </button>
              )}
            </span>
          )}
          {can('opportunity.manage') && (
            <Button icon={Plus} onClick={() => setForm({ mode: 'create' })}>
              Add deal
            </Button>
          )}
        </div>
      </div>

      {notice && (
        <div
          role={notice.tone === 'error' ? 'alert' : 'status'}
          className={`flex items-center gap-2 rounded-lg px-4 py-2.5 text-sm font-medium ${
            notice.tone === 'error'
              ? 'bg-[var(--status-overdue-bg)] text-[var(--status-overdue-text)]'
              : 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]'
          }`}
        >
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          {notice.text}
        </div>
      )}

      <PipelineSummaryStrip summary={summary.data} isLoading={summary.isLoading} />

      <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5 shadow-xs">
        {/* Toolbar */}
        <div className="mb-4 flex flex-wrap items-center gap-3">
          <div className="relative w-full sm:w-64 sm:flex-none">
            <label htmlFor="pipeline-search" className="sr-only">
              Search deals
            </label>
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[var(--text-secondary)]" />
            <input
              id="pipeline-search"
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search deal, account or contact"
              className="w-full rounded-lg border border-[var(--border)] bg-[var(--surface)] py-2 pr-3 pl-9 text-sm text-[var(--text)] shadow-xs placeholder:text-[var(--text-secondary)] placeholder:opacity-70 focus:border-[var(--btn-primary)] focus:outline-none focus:ring-2 focus:ring-[var(--tag-bg)]"
            />
          </div>
          <div className="grid w-full grid-cols-1 gap-3 sm:w-auto sm:grid-cols-3">
            <div className="sm:w-36">
              <label htmlFor="pipeline-scope" className="sr-only">
                Whose deals
              </label>
              <select id="pipeline-scope" value={scope} onChange={(e) => setScope(e.target.value as 'me' | 'everyone')} className={selectClass}>
                <option value="me">My deals</option>
                <option value="everyone">Everyone</option>
              </select>
            </div>
            <div className="sm:w-48">
              <label htmlFor="pipeline-business-line" className="sr-only">
                Business line
              </label>
              <select id="pipeline-business-line" value={businessLineId} onChange={(e) => setBusinessLineId(e.target.value)} className={selectClass}>
                <option value="">All business lines</option>
                {(businessLines.data ?? []).map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="sm:w-48">
              <label htmlFor="pipeline-service" className="sr-only">
                Service
              </label>
              <select id="pipeline-service" value={serviceId} onChange={(e) => setServiceId(e.target.value)} className={selectClass}>
                <option value="">All services</option>
                {(services.data ?? []).map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name}
                  </option>
                ))}
              </select>
            </div>
          </div>
          <div className="flex items-center gap-3 sm:ml-auto">
            {(board.isFetching || changeStage.isPending) && !board.isLoading && (
              <span className="text-xs text-[var(--text-secondary)]" aria-live="polite">
                Updating…
              </span>
            )}
            <div className="inline-flex rounded-lg border border-[var(--border)] p-0.5" role="group" aria-label="View">
              {([
                { id: 'board', label: 'Board', icon: Columns3 },
                { id: 'list', label: 'List', icon: List },
              ] as const).map((v) => (
                <button
                  key={v.id}
                  type="button"
                  aria-pressed={view === v.id}
                  onClick={() => setView(v.id)}
                  className={`inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-semibold transition cursor-pointer ${
                    view === v.id ? 'bg-[var(--tag-bg)] text-[var(--tag-text)]' : 'text-[var(--text-secondary)] hover:text-[var(--text)]'
                  }`}
                >
                  <v.icon className="h-3.5 w-3.5" />
                  {v.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        {view === 'board' ? (
          board.isError ? (
            <ErrorState message={board.error?.message || 'Failed to load the pipeline.'} onRetry={() => board.refetch()} />
          ) : board.isLoading || !board.data ? (
            <div className="grid gap-3 xl:grid-cols-5" aria-busy="true">
              {[0, 1, 2, 3, 4].map((i) => (
                <div key={i} className="h-64 animate-pulse rounded-xl bg-[var(--background)]" />
              ))}
            </div>
          ) : (
            <PipelineBoard
              columns={board.data.columns}
              canManage={canManage}
              canReopen={isAdmin}
              onMove={requestMove}
              onEdit={(deal) => setForm({ mode: 'edit', deal })}
            />
          )
        ) : (
          <OpportunityTable filters={filters} canManage={canManage} onEdit={(deal) => setForm({ mode: 'edit', deal })} />
        )}
      </section>

      {form.mode !== 'closed' && (
        <OpportunityFormModal
          key={form.mode === 'edit' ? form.deal.id : 'new'}
          deal={form.mode === 'edit' ? form.deal : null}
          onClose={() => setForm({ mode: 'closed' })}
          onSaved={(saved, mode) => {
            setForm({ mode: 'closed' });
            setNotice({
              tone: 'success',
              text: mode === 'created' ? `${saved.name} added to Qualified.` : `${saved.name} saved.`,
            });
          }}
        />
      )}

      {stageTarget && (
        <ChangeStageDialog
          key={`${stageTarget.deal.id}-${stageTarget.stage}`}
          deal={stageTarget.deal}
          stage={stageTarget.stage}
          onClose={() => setStageTarget(null)}
          onDone={(saved) => {
            setStageTarget(null);
            setNotice({
              tone: 'success',
              text:
                saved.stage === 'WON'
                  ? `${saved.name} won: ${formatMoney(saved.finalValue ?? saved.estimatedValue, saved.currency)}.`
                  : saved.stage === 'LOST'
                    ? `${saved.name} marked lost.`
                    : `${saved.name} reopened in ${STAGE_LABELS[saved.stage]}.`,
            });
          }}
        />
      )}

      {rateOpen && rate.data && (
        <ExchangeRateDialog
          current={rate.data}
          onClose={() => setRateOpen(false)}
          onSaved={(saved) => {
            setRateOpen(false);
            setNotice({ tone: 'success', text: `Rate saved: 1 USD = ${saved.usdToThb} THB. Open deal totals updated.` });
          }}
        />
      )}
    </div>
  );
};

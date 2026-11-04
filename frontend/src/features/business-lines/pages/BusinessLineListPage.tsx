import React, { useState, useMemo, useCallback, useEffect } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Plus } from 'lucide-react';
import {
  useBusinessLines,
  useCreateBusinessLine,
  useUpdateBusinessLine,
  useToggleBusinessLineStatus,
} from '../hooks/useBusinessLines';
import type { BusinessLineFilters, BusinessLineListItem } from '../types';
import type { BusinessLineFormValues } from '../schemas/businessLineSchema';
import { BusinessLineFiltersBar } from '../components/BusinessLineFiltersBar';
import { BusinessLineTable } from '../components/BusinessLineTable';
import { BusinessLineModalDialog } from '../components/BusinessLineModalDialog';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { LoadingSkeleton, EmptyState, ErrorState } from '../../../components/common/WidgetState';
import { usePermissions } from '../../../lib/permissions';

export const BusinessLineListPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const { can } = usePermissions();
  const canCreate = can('businessLine.create');

  // Modal Dialog state (Create / Edit)
  const [isFormModalOpen, setIsFormModalOpen] = useState(false);
  const [editingLine, setEditingLine] = useState<BusinessLineListItem | null>(null);

  // Status toggle confirm dialog state
  const [statusConfirmTarget, setStatusConfirmTarget] = useState<BusinessLineListItem | null>(null);

  // User action feedback toast
  const [actionFeedback, setActionFeedback] = useState<string | null>(null);

  // Auto-dismiss feedback toast after 3 seconds
  useEffect(() => {
    if (!actionFeedback) return;
    const timer = setTimeout(() => setActionFeedback(null), 3000);
    return () => clearTimeout(timer);
  }, [actionFeedback]);

  // Mutations
  const createMutation = useCreateBusinessLine();
  const updateMutation = useUpdateBusinessLine();
  const toggleStatusMutation = useToggleBusinessLineStatus();

  // Parse filters from URL query parameters
  const filters: BusinessLineFilters = useMemo(() => {
    return {
      q: searchParams.get('q') || undefined,
      status: searchParams.get('status') || undefined,
      hasDealSide: searchParams.get('hasDealSide') || undefined,
      page: searchParams.get('page') ? parseInt(searchParams.get('page')!, 10) : 0,
      size: searchParams.get('size') ? parseInt(searchParams.get('size')!, 10) : 10,
      sort: searchParams.get('sort') || 'name,asc',
    };
  }, [searchParams]);

  // Sync state changes back to URL search params
  const updateFilters = useCallback(
    (newParams: Partial<BusinessLineFilters>) => {
      setSearchParams(
        (prev) => {
          const updated = new URLSearchParams(prev);
          Object.entries(newParams).forEach(([key, value]) => {
            if (value === undefined || value === null || value === '') {
              updated.delete(key);
            } else {
              updated.set(key, String(value));
            }
          });
          return updated;
        },
        { replace: true }
      );
    },
    [setSearchParams]
  );

  const resetFilters = useCallback(() => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.delete('q');
        next.delete('status');
        next.delete('hasDealSide');
        next.set('page', '0');
        return next;
      },
      { replace: true }
    );
  }, [setSearchParams]);

  // Query business lines
  const { data, isLoading, isError, error, refetch } = useBusinessLines(filters);

  // Handlers for modal
  const handleOpenCreate = () => {
    setEditingLine(null);
    setIsFormModalOpen(true);
  };

  const handleOpenEdit = (line: BusinessLineListItem) => {
    setEditingLine(line);
    setIsFormModalOpen(true);
  };

  const handleSaveForm = async (
    values: BusinessLineFormValues & { confirmClearDealSide?: boolean }
  ) => {
    if (editingLine) {
      await updateMutation.mutateAsync({
        id: editingLine.id,
        data: values,
      });
      setActionFeedback(`Business line "${values.name}" updated successfully.`);
    } else {
      await createMutation.mutateAsync(values);
      setActionFeedback(`Business line "${values.name}" created successfully.`);
    }
  };

  // Status toggle confirmation
  const handleInitiateToggleStatus = (line: BusinessLineListItem) => {
    setStatusConfirmTarget(line);
  };

  const handleConfirmToggleStatus = async () => {
    if (!statusConfirmTarget) return;

    try {
      await toggleStatusMutation.mutateAsync(statusConfirmTarget.id);
      const nextStatus = statusConfirmTarget.status === 'ACTIVE' ? 'deactivated' : 'activated';
      setActionFeedback(`Business line "${statusConfirmTarget.name}" has been ${nextStatus}.`);
    } catch (err) {
      console.error('Failed to toggle business line status:', err);
      setActionFeedback('Failed to update status. Please try again.');
    } finally {
      setStatusConfirmTarget(null);
    }
  };

  return (
    <div className="space-y-6">
      {/* Toast Feedback Banner */}
      {actionFeedback && (
        <div
          role="status"
          style={{
            backgroundColor: 'var(--status-info-bg)',
            borderColor: 'var(--status-info-text)',
            color: 'var(--status-info-text)',
          }}
          className="p-3.5 rounded-xl border text-sm font-medium flex items-center justify-between shadow-xs animate-in fade-in slide-in-from-top-2"
        >
          <span>{actionFeedback}</span>
          <button
            type="button"
            onClick={() => setActionFeedback(null)}
            className="text-xs uppercase font-bold tracking-wider hover:underline ml-4 cursor-pointer"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2.5">
            <h1 style={{ color: 'var(--text)' }} className="text-xl sm:text-2xl font-bold tracking-tight">
              Business Lines
            </h1>
            {data && (
              <span
                style={{
                  backgroundColor: 'var(--tag-bg)',
                  color: 'var(--tag-text)',
                }}
                className="text-xs font-semibold px-2 py-0.5 rounded-full"
              >
                {data.totalElements} total
              </span>
            )}
          </div>
          <p style={{ color: 'var(--text-secondary)' }} className="text-xs sm:text-sm mt-1">
            Master data classifications, operational sectors, and deal-side requirement rules.
          </p>
        </div>

        {canCreate && (
          <button
            type="button"
            onClick={handleOpenCreate}
            style={{
              backgroundColor: 'var(--btn-primary)',
              color: 'var(--btn-primary-text)',
            }}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold hover:opacity-95 transition-opacity shadow-xs cursor-pointer self-start sm:self-auto"
          >
            <Plus className="w-4 h-4" />
            <span>New Business Line</span>
          </button>
        )}
      </div>

      {/* Filter Bar */}
      <BusinessLineFiltersBar
        filters={filters}
        onFilterChange={updateFilters}
        onResetFilters={resetFilters}
      />

      {/* Table / Content States */}
      {isLoading ? (
        <LoadingSkeleton />
      ) : isError ? (
        <ErrorState
          message={(error as Error)?.message || 'An unexpected error occurred while fetching business lines.'}
          onRetry={() => refetch()}
        />
      ) : !data || data.content.length === 0 ? (
        <EmptyState
          title="No Business Lines Found"
          description={
            filters.q || filters.status || filters.hasDealSide
              ? 'No business lines match your active filter criteria. Try adjusting or clearing your filters.'
              : 'No business lines configured yet. Click "New Business Line" to create the first line.'
          }
        />
      ) : (
        <BusinessLineTable
          businessLines={data.content}
          totalElements={data.totalElements}
          page={data.page}
          size={data.size}
          sort={filters.sort}
          onPageChange={(newPage) => updateFilters({ page: newPage })}
          onSizeChange={(newSize) => updateFilters({ size: newSize, page: 0 })}
          onSortChange={(newSort) => updateFilters({ sort: newSort, page: 0 })}
          onEdit={handleOpenEdit}
          onToggleStatus={handleInitiateToggleStatus}
        />
      )}

      {/* Create / Edit Modal Dialog */}
      <BusinessLineModalDialog
        isOpen={isFormModalOpen}
        initialData={editingLine}
        isLoading={createMutation.isPending || updateMutation.isPending}
        onClose={() => {
          setIsFormModalOpen(false);
          setEditingLine(null);
        }}
        onSubmit={handleSaveForm}
      />

      {/* Confirm Status Toggle Dialog (Activate / Deactivate) */}
      <ConfirmDialog
        isOpen={Boolean(statusConfirmTarget)}
        title={
          statusConfirmTarget?.status === 'ACTIVE'
            ? 'Deactivate Business Line?'
            : 'Activate Business Line?'
        }
        message={
          statusConfirmTarget?.status === 'ACTIVE'
            ? `Are you sure you want to deactivate "${statusConfirmTarget.name}"? Deactivating keeps it on existing accounts but removes it from new-account creation dropdowns.`
            : `Are you sure you want to activate "${statusConfirmTarget?.name}"? It will immediately become available in new account dropdowns.`
        }
        confirmLabel={statusConfirmTarget?.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
        cancelLabel="Cancel"
        isDestructive={statusConfirmTarget?.status === 'ACTIVE'}
        isLoading={toggleStatusMutation.isPending}
        onConfirm={handleConfirmToggleStatus}
        onClose={() => setStatusConfirmTarget(null)}
      />
    </div>
  );
};

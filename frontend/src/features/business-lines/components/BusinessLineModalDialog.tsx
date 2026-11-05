import React, { useEffect, useState, useRef } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { X, Loader2, AlertCircle } from 'lucide-react';
import { businessLineSchema, type BusinessLineFormValues } from '../schemas/businessLineSchema';
import type { BusinessLineListItem } from '../types';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';

interface BusinessLineModalDialogProps {
  isOpen: boolean;
  initialData?: BusinessLineListItem | null;
  isLoading?: boolean;
  onClose: () => void;
  onSubmit: (values: BusinessLineFormValues & { confirmClearDealSide?: boolean }) => Promise<void>;
}

export const BusinessLineModalDialog: React.FC<BusinessLineModalDialogProps> = ({
  isOpen,
  initialData,
  isLoading = false,
  onClose,
  onSubmit,
}) => {
  const isEdit = Boolean(initialData);
  const [serverErrors, setServerErrors] = useState<Record<string, string>>({});
  const [dealSideClearPrompt, setDealSideClearPrompt] = useState<{
    isOpen: boolean;
    affectedCount: number;
    pendingValues: BusinessLineFormValues | null;
  }>({
    isOpen: false,
    affectedCount: 0,
    pendingValues: null,
  });

  const nameInputRef = useRef<HTMLInputElement>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isDirty, isSubmitting },
  } = useForm<BusinessLineFormValues>({
    resolver: zodResolver(businessLineSchema),
    defaultValues: {
      name: '',
      description: '',
      status: 'ACTIVE',
      hasDealSide: false,
    },
  });

  const [prevOpen, setPrevOpen] = useState(isOpen);
  if (isOpen !== prevOpen) {
    setPrevOpen(isOpen);
    if (isOpen) {
      setServerErrors({});
    }
  }

  // Reset form with initialData whenever dialog opens or initialData changes
  useEffect(() => {
    if (isOpen) {
      reset({
        name: initialData?.name || '',
        description: initialData?.description || '',
        status: initialData?.status || 'ACTIVE',
        hasDealSide: initialData?.hasDealSide ?? false,
      });
      setTimeout(() => nameInputRef.current?.focus(), 50);
    }
  }, [isOpen, initialData, reset]);

  // Window unload guard
  useEffect(() => {
    const handleBeforeUnload = (e: BeforeUnloadEvent) => {
      if (isDirty && isOpen) {
        e.preventDefault();
        e.returnValue = '';
      }
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [isDirty, isOpen]);

  if (!isOpen) return null;

  const handleCloseAttempt = () => {
    if (isDirty) {
      const confirmDiscard = window.confirm(
        'You have unsaved changes. Are you sure you want to discard them?'
      );
      if (!confirmDiscard) return;
    }
    onClose();
  };

  const handleFormSubmit = async (values: BusinessLineFormValues) => {
    setServerErrors({});

    try {
      await onSubmit(values);
      onClose();
    } catch (err: unknown) {
      const errorObj = err as {
        status?: number;
        affectedAccounts?: number;
        message?: string;
        errors?: Array<{ field: string; message: string }>;
        response?: {
          status?: number;
          data?: {
            status?: number;
            affectedAccounts?: number;
            message?: string;
            errors?: Array<{ field: string; message: string }>;
          };
        };
      };

      const resData = errorObj.response?.data || errorObj;

      // Handle 409 conflict when disabling deal side with affected accounts
      if (
        (errorObj.status === 409 || errorObj.response?.status === 409) &&
        resData.affectedAccounts &&
        resData.affectedAccounts > 0
      ) {
        setDealSideClearPrompt({
          isOpen: true,
          affectedCount: resData.affectedAccounts,
          pendingValues: values,
        });
        return;
      }

      // Handle field-level validation errors (including 409 duplicate name)
      if (resData.errors && Array.isArray(resData.errors)) {
        const fieldMap: Record<string, string> = {};
        resData.errors.forEach((e) => {
          fieldMap[e.field] = e.message;
        });
        setServerErrors(fieldMap);
      } else {
        setServerErrors({
          form: resData.message || 'An unexpected error occurred while saving the service.',
        });
      }
    }
  };

  const handleConfirmClearDealSide = async () => {
    if (!dealSideClearPrompt.pendingValues) return;

    try {
      await onSubmit({
        ...dealSideClearPrompt.pendingValues,
        confirmClearDealSide: true,
      });
      setDealSideClearPrompt({ isOpen: false, affectedCount: 0, pendingValues: null });
      onClose();
    } catch (err: unknown) {
      const errorObj = err as { message?: string };
      setServerErrors({
        form: errorObj.message || 'Failed to update service with deal side clearing.',
      });
      setDealSideClearPrompt({ isOpen: false, affectedCount: 0, pendingValues: null });
    }
  };

  const isWorking = isLoading || isSubmitting;

  return (
    <>
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="business-line-modal-title"
        className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs animate-in fade-in duration-150"
      >
        {/* Backdrop */}
        <div
          className="fixed inset-0"
          onClick={() => !isWorking && handleCloseAttempt()}
          aria-hidden="true"
        />

        {/* Modal Card */}
        <div
          style={{
            backgroundColor: 'var(--surface)',
            borderColor: 'var(--border)',
            color: 'var(--text)',
          }}
          className="relative z-10 w-full max-w-lg rounded-2xl border p-6 shadow-xl space-y-5 animate-in zoom-in-95 duration-150"
        >
          {/* Header */}
          <div className="flex items-center justify-between pb-3 border-b border-slate-100 dark:border-slate-700">
            <h3 id="business-line-modal-title" className="text-lg font-bold tracking-tight">
              {isEdit ? 'Edit Service' : 'Create Service'}
            </h3>
            <button
              type="button"
              disabled={isWorking}
              onClick={handleCloseAttempt}
              className="p-1 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer disabled:opacity-50"
              aria-label="Close dialog"
            >
              <X className="w-5 h-5" />
            </button>
          </div>

          {/* Form Banner Error */}
          {serverErrors.form && (
            <div
              style={{
                backgroundColor: 'var(--status-overdue-bg)',
                borderColor: 'var(--status-overdue-text)',
                color: 'var(--status-overdue-text)',
              }}
              className="p-3 rounded-lg border text-xs flex items-center gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{serverErrors.form}</span>
            </div>
          )}

          <form onSubmit={handleSubmit(handleFormSubmit)} className="space-y-4">
            {/* Name Field */}
            <div>
              <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
                Name <span className="text-red-500">*</span>
              </label>
              <input
                type="text"
                {...register('name')}
                ref={(e) => {
                  register('name').ref(e);
                  (nameInputRef as React.MutableRefObject<HTMLInputElement | null>).current = e;
                }}
                placeholder="e.g. Strategy & Growth, Financial / M&A"
                style={{
                  borderColor:
                    errors.name || serverErrors.name
                      ? 'var(--status-overdue-text)'
                      : 'var(--border)',
                  backgroundColor: 'var(--background)',
                  color: 'var(--text)',
                }}
                className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20"
              />
              {errors.name && (
                <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                  {errors.name.message}
                </p>
              )}
              {serverErrors.name && (
                <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                  {serverErrors.name}
                </p>
              )}
            </div>

            {/* Description Field */}
            <div>
              <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
                Description (Max 500 characters)
              </label>
              <textarea
                rows={3}
                {...register('description')}
                placeholder="Describe this service's focus and scope..."
                style={{
                  borderColor:
                    errors.description || serverErrors.description
                      ? 'var(--status-overdue-text)'
                      : 'var(--border)',
                  backgroundColor: 'var(--background)',
                  color: 'var(--text)',
                }}
                className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20 resize-none"
              />
              {errors.description && (
                <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                  {errors.description.message}
                </p>
              )}
            </div>

            {/* Status Select */}
            <div>
              <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
                Status
              </label>
              <select
                {...register('status')}
                style={{
                  borderColor: 'var(--border)',
                  backgroundColor: 'var(--background)',
                  color: 'var(--text)',
                }}
                className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer"
              >
                <option value="ACTIVE">ACTIVE</option>
                <option value="INACTIVE">INACTIVE</option>
              </select>
              <p style={{ color: 'var(--text-secondary)' }} className="text-[11px] mt-1 leading-normal">
                Deactivating a line keeps it on existing accounts but removes it from new-account dropdowns.
              </p>
            </div>

            {/* Enable Deal Side Checkbox */}
            <div
              style={{
                backgroundColor: 'var(--background)',
                borderColor: 'var(--border)',
              }}
              className="p-3.5 rounded-xl border flex items-start gap-3"
            >
              <input
                id="enable-deal-side-checkbox"
                type="checkbox"
                {...register('hasDealSide')}
                className="mt-1 h-4 w-4 rounded border-slate-300 dark:border-slate-600 text-teal-600 dark:text-teal-400 focus:ring-teal-500 cursor-pointer"
              />
              <div className="space-y-0.5">
                <label
                  htmlFor="enable-deal-side-checkbox"
                  style={{ color: 'var(--text)' }}
                  className="text-sm font-semibold cursor-pointer select-none"
                >
                  Enable Deal Side
                </label>
                <p style={{ color: 'var(--text-secondary)' }} className="text-xs leading-relaxed">
                  When enabled, accounts in this service must choose Buy side or Sell side. Other services never show a deal side.
                </p>
              </div>
            </div>

            {/* Actions */}
            <div className="pt-3 flex items-center justify-end gap-2.5">
              <button
                type="button"
                disabled={isWorking}
                onClick={handleCloseAttempt}
                style={{
                  backgroundColor: 'var(--btn-secondary-bg)',
                  borderColor: 'var(--btn-secondary-border)',
                  color: 'var(--btn-secondary-text)',
                }}
                className="px-4 py-2 rounded-lg text-sm font-semibold border hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors disabled:opacity-50 cursor-pointer"
              >
                Cancel
              </button>

              <button
                type="submit"
                disabled={isWorking}
                style={{
                  backgroundColor: 'var(--btn-primary)',
                  color: 'var(--btn-primary-text)',
                }}
                className="inline-flex items-center gap-2 px-5 py-2 rounded-lg text-sm font-semibold hover:opacity-95 transition-opacity disabled:opacity-50 shadow-xs cursor-pointer"
              >
                {isWorking && <Loader2 className="w-4 h-4 animate-spin" />}
                <span>{isEdit ? 'Save Changes' : 'Create Service'}</span>
              </button>
            </div>
          </form>
        </div>
      </div>

      {/* Confirmation Dialog: Clearing Deal Side on Existing Accounts */}
      <ConfirmDialog
        isOpen={dealSideClearPrompt.isOpen}
        title="Clear Existing Deal Side Values?"
        message={`${dealSideClearPrompt.affectedCount} account${
          dealSideClearPrompt.affectedCount === 1 ? '' : 's'
        } currently have a deal side. Saving will clear their deal side values.`}
        confirmLabel="Confirm & Clear Values"
        cancelLabel="Keep Deal Side Enabled"
        isDestructive={true}
        isLoading={isWorking}
        onConfirm={handleConfirmClearDealSide}
        onClose={() => setDealSideClearPrompt({ isOpen: false, affectedCount: 0, pendingValues: null })}
      />
    </>
  );
};

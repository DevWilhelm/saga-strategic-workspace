import React, { useEffect, useState } from 'react';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, Link } from 'react-router-dom';
import { Save, AlertCircle, Loader2 } from 'lucide-react';
import { createAccountSchema, type AccountFormValues } from '../schemas/accountSchema';
import { useAccountLookups, useSaveAccount } from '../hooks/useAccounts';
import { useBusinessLineOptions } from '../../business-lines/hooks/useBusinessLineOptions';
import type { AccountDetail, Tier, DealSide, AccountStatus } from '../../../types/account';
import { useAuth } from '../../../context/AuthContext';
import { usePermissions } from '../../../auth/permissions';

interface AccountFormProps {
  initialData?: AccountDetail;
  isEdit?: boolean;
}

export const AccountForm: React.FC<AccountFormProps> = ({ initialData, isEdit = false }) => {
  const navigate = useNavigate();
  const { data: lookups } = useAccountLookups();
  const saveMutation = useSaveAccount();
  const { user } = useAuth();
  const { can } = usePermissions();
  const canReassignOwner = can('account.reassignOwner');
  const [serverErrors, setServerErrors] = useState<Record<string, string>>({});

  const { data: businessLineOptions = [], isLoading: isLoadingLines } = useBusinessLineOptions();

  // If editing an account whose current business line is inactive, include it in dropdown
  const allLineOptions = React.useMemo(() => {
    if (!initialData?.businessLine) return businessLineOptions;
    const exists = businessLineOptions.some((o) => o.id === initialData.businessLine.id);
    if (!exists) {
      return [
        {
          id: initialData.businessLine.id,
          name: `${initialData.businessLine.name} (Inactive)`,
          hasDealSide: initialData.businessLine.hasDealSide,
        },
        ...businessLineOptions,
      ];
    }
    return businessLineOptions;
  }, [businessLineOptions, initialData?.businessLine]);

  const hasDealSideMap = React.useMemo(() => {
    const map: Record<string, boolean> = {};
    allLineOptions.forEach((line) => {
      map[line.id] = line.hasDealSide;
    });
    return map;
  }, [allLineOptions]);

  const schema = React.useMemo(() => createAccountSchema(hasDealSideMap), [hasDealSideMap]);

  const {
    register,
    handleSubmit,
    control,
    watch,
    setValue,
    getValues,
    formState: { errors, isDirty, isSubmitting },
  } = useForm<AccountFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      name: initialData?.name || '',
      stage: initialData?.stage || 'PRELIMINARY',
      businessLineId: initialData?.businessLineId || initialData?.businessLine?.id || '',
      categoryId: initialData?.categoryId || '',
      subCategoryId: initialData?.subCategoryId || '',
      serviceId: initialData?.serviceId || '',
      tier: (initialData?.tier as Tier) || 'TIER_1',
      ownerId: initialData?.ownerId || (!canReassignOwner && user?.id ? user.id : ''),
      status: (initialData?.status as AccountStatus) || 'ACTIVE',
      dealSide: (initialData?.dealSide as DealSide) || null,
      country: initialData?.country || 'Thailand',
      websiteUrl: initialData?.websiteUrl || '',
      sourceRef: initialData?.sourceRef || '',
      note: initialData?.note || '',
    },
  });

  const watchedStage = watch('stage');
  const selectedBusinessLineId = watch('businessLineId');
  const selectedLineHasDealSide = Boolean(
    selectedBusinessLineId && hasDealSideMap[selectedBusinessLineId]
  );

  // Clear deal side when switched to a business line that does not support deal side
  useEffect(() => {
    if (selectedBusinessLineId && !selectedLineHasDealSide) {
      setValue('dealSide', null);
    }
  }, [selectedBusinessLineId, selectedLineHasDealSide, setValue]);

  const selectedCategoryId = watch('categoryId');
  const selectedSubCategoryId = watch('subCategoryId');

  // Dependent sub-categories: reset subCategoryId if selected category changes
  const filteredSubCategories = React.useMemo(() => {
    return lookups?.subCategories.filter((s) => s.categoryId === selectedCategoryId) || [];
  }, [lookups?.subCategories, selectedCategoryId]);

  useEffect(() => {
    // Until the lookups load there are no sub-categories to check against; resetting then
    // would wipe the saved sub-category every time an account is edited.
    if (!lookups) return;
    if (selectedCategoryId && selectedSubCategoryId) {
      const stillValid = filteredSubCategories.some((s) => s.id === selectedSubCategoryId);
      if (!stillValid) {
        setValue('subCategoryId', '');
      }
    }
  }, [lookups, selectedCategoryId, selectedSubCategoryId, filteredSubCategories, setValue]);

  // These selects mount before their options load, so the browser can't show the saved values
  // yet (it shows the placeholder). Re-apply the form's values once the options are there.
  useEffect(() => {
    if (!lookups) return;
    (['categoryId', 'subCategoryId', 'serviceId', 'ownerId'] as const).forEach((field) => {
      const value = getValues(field);
      if (value) setValue(field, value);
    });
  }, [lookups, getValues, setValue]);

  // Window unload guard
  useEffect(() => {
    const handleBeforeUnload = (e: BeforeUnloadEvent) => {
      if (isDirty) {
        e.preventDefault();
        e.returnValue = '';
      }
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [isDirty]);

  const onSubmit = async (values: AccountFormValues) => {
    setServerErrors({});

    try {
      const submissionData: AccountFormValues = {
        ...values,
        stage: values.stage || 'PRELIMINARY',
        ownerId: !canReassignOwner ? (initialData?.ownerId || user?.id || values.ownerId) : values.ownerId,
        dealSide: selectedLineHasDealSide ? values.dealSide : null,
      };

      const savedAccount = await saveMutation.mutateAsync({
        id: isEdit ? initialData?.id : undefined,
        data: submissionData,
      });

      // Navigate to detail page on success
      navigate(`/accounts/${savedAccount.id}`, { replace: true });
    } catch (err: unknown) {
      const errorObj = err as {
        errors?: Array<{ field: string; message: string }>;
        message?: string;
      };

      if (errorObj.errors && Array.isArray(errorObj.errors)) {
        const map: Record<string, string> = {};
        errorObj.errors.forEach((e) => {
          map[e.field] = e.message;
        });
        setServerErrors(map);
      } else {
        setServerErrors({
          form: errorObj.message || 'An unexpected error occurred while saving the account.',
        });
      }
    }
  };

  const handleCancel = (e: React.MouseEvent) => {
    if (isDirty) {
      const confirmLeave = window.confirm(
        'You have unsaved changes. Are you sure you want to discard them?'
      );
      if (!confirmLeave) {
        e.preventDefault();
      }
    }
  };

  return (
    <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
      {/* Top Banner Error if generic */}
      {serverErrors.form && (
        <div
          style={{
            backgroundColor: 'var(--status-overdue-bg)',
            borderColor: 'var(--status-overdue-text)',
            color: 'var(--status-overdue-text)',
          }}
          className="p-4 rounded-lg border text-sm flex items-center gap-2"
        >
          <AlertCircle className="w-5 h-5 shrink-0" />
          <span>{serverErrors.form}</span>
        </div>
      )}

      {/* Primary Card: Account Core Details */}
      <div
        style={{
          backgroundColor: 'var(--surface)',
          borderColor: 'var(--border)',
        }}
        className="p-6 rounded-xl border shadow-xs space-y-5"
      >
        <h3 style={{ color: 'var(--text)' }} className="text-base font-bold pb-2 border-b border-slate-100 dark:border-slate-700">
          Core Profile & Ownership
        </h3>

        {/* Stage Selector (same pattern as the Contact form) */}
        <div>
          <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-2">
            Account Lifecycle Stage <span className="text-red-500">*</span>
          </label>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => setValue('stage', 'PRELIMINARY', { shouldDirty: true })}
              aria-pressed={watchedStage === 'PRELIMINARY'}
              className={`flex items-start gap-3 p-3.5 rounded-xl border text-left transition-all cursor-pointer ${
                watchedStage === 'PRELIMINARY'
                  ? 'border-amber-500 bg-amber-50/70 dark:bg-amber-950/20 text-amber-900 dark:text-amber-200 ring-2 ring-amber-500/30'
                  : 'border-[var(--border)] hover:bg-[var(--table-header-bg)] text-slate-600 dark:text-slate-400'
              }`}
            >
              <span className="w-3 h-3 rounded-full mt-0.5 shrink-0 bg-amber-500 shadow-xs" />
              <div>
                <div className="font-semibold text-xs text-slate-900 dark:text-slate-100 flex items-center gap-1.5">
                  Preliminary Account
                  <span className="text-[10px] font-normal px-1.5 py-0.5 rounded bg-amber-100 dark:bg-amber-900/40 text-amber-800 dark:text-amber-300">
                    Unapproached
                  </span>
                </div>
                <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-1 leading-relaxed">
                  Target company not yet met or interviewed. Stored for research, market mapping, and initial outreach.
                </p>
              </div>
            </button>

            <button
              type="button"
              onClick={() => setValue('stage', 'INTERVIEWED', { shouldDirty: true })}
              aria-pressed={watchedStage === 'INTERVIEWED'}
              className={`flex items-start gap-3 p-3.5 rounded-xl border text-left transition-all cursor-pointer ${
                watchedStage === 'INTERVIEWED'
                  ? 'border-indigo-500 bg-indigo-50/70 dark:bg-indigo-950/20 text-indigo-900 dark:text-indigo-200 ring-2 ring-indigo-500/30'
                  : 'border-[var(--border)] hover:bg-[var(--table-header-bg)] text-slate-600 dark:text-slate-400'
              }`}
            >
              <span className="w-3 h-3 rounded-full mt-0.5 shrink-0 bg-indigo-500 shadow-xs" />
              <div>
                <div className="font-semibold text-xs text-slate-900 dark:text-slate-100 flex items-center gap-1.5">
                  Interviewed Account
                  <span className="text-[10px] font-normal px-1.5 py-0.5 rounded bg-indigo-100 dark:bg-indigo-900/40 text-indigo-800 dark:text-indigo-300">
                    Active PIC
                  </span>
                </div>
                <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-1 leading-relaxed">
                  Company already met or interviewed. Led by an active owner for relationship building.
                </p>
              </div>
            </button>
          </div>
          <input type="hidden" {...register('stage')} />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
          {/* Name (Required, max 200) */}
          <div className="sm:col-span-2">
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Account Name <span className="text-red-500">*</span>
            </label>
            <input
              type="text"
              {...register('name')}
              placeholder="e.g. Bangkok Medical Consortium"
              style={{
                borderColor: errors.name || serverErrors.name ? 'var(--status-overdue-text)' : 'var(--border)',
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

          {/* Business Line (Required) */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Service <span className="text-red-500">*</span>
            </label>
            <select
              {...register('businessLineId')}
              disabled={isLoadingLines}
              style={{
                borderColor: errors.businessLineId || serverErrors.businessLineId ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer disabled:opacity-50"
            >
              <option value="">Select Service...</option>
              {allLineOptions.map((line) => (
                <option key={line.id} value={line.id}>
                  {line.name}
                </option>
              ))}
            </select>
            {errors.businessLineId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.businessLineId.message}
              </p>
            )}
            {serverErrors.businessLineId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {serverErrors.businessLineId}
              </p>
            )}
          </div>

          {/* Tier (Required) */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Client Tier <span className="text-red-500">*</span>
            </label>
            <select
              {...register('tier')}
              style={{
                borderColor: errors.tier || serverErrors.tier ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer"
            >
              <option value="TIER_1">Tier 1 (Key Strategic)</option>
              <option value="TIER_2">Tier 2 (Growth Target)</option>
              <option value="TIER_3">Tier 3 (Standard Portfolio)</option>
            </select>
            {errors.tier && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.tier.message}
              </p>
            )}
          </div>

          {/* Category (Required) */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Category <span className="text-red-500">*</span>
            </label>
            <select
              {...register('categoryId')}
              style={{
                borderColor: errors.categoryId || serverErrors.categoryId ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer"
            >
              <option value="">Select Category...</option>
              {lookups?.categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
            {errors.categoryId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.categoryId.message}
              </p>
            )}
            {serverErrors.categoryId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {serverErrors.categoryId}
              </p>
            )}
          </div>

          {/* SubCategory (Optional, dependent on Category) */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Sub-Category (Optional)
            </label>
            <select
              {...register('subCategoryId')}
              disabled={!selectedCategoryId}
              style={{
                borderColor: errors.subCategoryId ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer disabled:opacity-50"
            >
              <option value="">
                {selectedCategoryId ? 'Select Sub-Category...' : 'Choose Category first'}
              </option>
              {filteredSubCategories.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </div>

          {/* Service (Required) */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Industry <span className="text-red-500">*</span>
            </label>
            <select
              {...register('serviceId')}
              style={{
                borderColor: errors.serviceId || serverErrors.serviceId ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer"
            >
              <option value="">Select Industry...</option>
              {lookups?.services.map((srv) => (
                <option key={srv.id} value={srv.id}>
                  {srv.name}
                </option>
              ))}
            </select>
            {errors.serviceId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.serviceId.message}
              </p>
            )}
            {serverErrors.serviceId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {serverErrors.serviceId}
              </p>
            )}
          </div>

          {/* Account Owner (Required) */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Account Owner <span className="text-red-500">*</span>
            </label>
            <select
              {...register('ownerId')}
              disabled={!canReassignOwner}
              style={{
                borderColor: errors.ownerId || serverErrors.ownerId ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: !canReassignOwner ? 'var(--table-header-bg)' : 'var(--background)',
                color: 'var(--text)',
                opacity: !canReassignOwner ? 0.85 : 1,
                cursor: !canReassignOwner ? 'not-allowed' : 'pointer',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none"
            >
              <option value="">Select Owner...</option>
              {lookups?.owners.map((owner) => (
                <option key={owner.id} value={owner.id}>
                  {owner.name} ({owner.code})
                </option>
              ))}
            </select>
            {!canReassignOwner && (
              <p style={{ color: 'var(--text-secondary)' }} className="text-[11px] mt-1">
                Account owner assignment can only be reallocated by administrators.
              </p>
            )}
            {errors.ownerId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.ownerId.message}
              </p>
            )}
            {serverErrors.ownerId && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {serverErrors.ownerId}
              </p>
            )}
          </div>
        </div>
      </div>

      {/* Secondary Card: Strategic Engagement & Metadata */}
      <div
        style={{
          backgroundColor: 'var(--surface)',
          borderColor: 'var(--border)',
        }}
        className="p-6 rounded-xl border shadow-xs space-y-5"
      >
        <h3 style={{ color: 'var(--text)' }} className="text-base font-bold pb-2 border-b border-slate-100 dark:border-slate-700">
          Engagement Details & Metadata
        </h3>

        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-5">
          {/* Status */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Account Status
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
          </div>

          {/* Deal Side (Only visible if selected business line has deal side enabled) */}
          {selectedLineHasDealSide && (
            <div>
              <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
                Deal Side <span className="text-red-500">*</span>
              </label>
              <Controller
                name="dealSide"
                control={control}
                render={({ field }) => (
                  <select
                    value={field.value || ''}
                    onChange={(e) => field.onChange(e.target.value || null)}
                    style={{
                      borderColor: errors.dealSide || serverErrors.dealSide ? 'var(--status-overdue-text)' : 'var(--border)',
                      backgroundColor: 'var(--background)',
                      color: 'var(--text)',
                    }}
                    className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none cursor-pointer"
                  >
                    <option value="">Select Deal Side...</option>
                    <option value="BUY_SIDE">BUY_SIDE</option>
                    <option value="SELL_SIDE">SELL_SIDE</option>
                  </select>
                )}
              />
              {errors.dealSide && (
                <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                  {errors.dealSide.message}
                </p>
              )}
              {serverErrors.dealSide && (
                <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                  {serverErrors.dealSide}
                </p>
              )}
            </div>
          )}

          {/* Country */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Country
            </label>
            <input
              type="text"
              {...register('country')}
              placeholder="e.g. Thailand"
              style={{
                borderColor: 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none"
            />
          </div>

          {/* Website URL */}
          <div className="sm:col-span-2">
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Website URL
            </label>
            <input
              type="text"
              {...register('websiteUrl')}
              placeholder="https://example.com"
              style={{
                borderColor: errors.websiteUrl || serverErrors.websiteUrl ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none"
            />
            {errors.websiteUrl && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.websiteUrl.message}
              </p>
            )}
            {serverErrors.websiteUrl && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {serverErrors.websiteUrl}
              </p>
            )}
          </div>

          {/* Source Reference */}
          <div>
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Source Reference
            </label>
            <input
              type="text"
              {...register('sourceRef')}
              placeholder="e.g. Conference Lead 2026"
              style={{
                borderColor: 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none"
            />
          </div>

          {/* Note (Max 2000) */}
          <div className="sm:col-span-3">
            <label style={{ color: 'var(--text)' }} className="block text-xs font-semibold uppercase mb-1">
              Internal Profile Note (Max 2000 chars)
            </label>
            <textarea
              {...register('note')}
              rows={4}
              placeholder="Strategic notes, syndicate priorities, executive briefing..."
              style={{
                borderColor: errors.note || serverErrors.note ? 'var(--status-overdue-text)' : 'var(--border)',
                backgroundColor: 'var(--background)',
                color: 'var(--text)',
              }}
              className="w-full px-3.5 py-2 text-sm rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20"
            />
            {errors.note && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {errors.note.message}
              </p>
            )}
            {serverErrors.note && (
              <p style={{ color: 'var(--status-overdue-text)' }} className="text-xs mt-1">
                {serverErrors.note}
              </p>
            )}
          </div>
        </div>
      </div>

      {/* Form Action Controls */}
      <div className="flex items-center justify-end gap-3 pt-2">
        <Link
          to={isEdit && initialData ? `/accounts/${initialData.id}` : '/accounts'}
          onClick={handleCancel}
          style={{
            backgroundColor: 'var(--btn-secondary-bg)',
            borderColor: 'var(--btn-secondary-border)',
            color: 'var(--btn-secondary-text)',
          }}
          className="px-4 py-2.5 rounded-lg text-sm font-semibold border hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors cursor-pointer"
        >
          Cancel
        </Link>

        <button
          type="submit"
          disabled={isSubmitting || saveMutation.isPending}
          style={{
            backgroundColor: 'var(--btn-primary)',
            color: 'var(--btn-primary-text)',
          }}
          className="inline-flex items-center gap-2 px-6 py-2.5 rounded-lg text-sm font-semibold shadow-xs hover:opacity-95 transition-opacity disabled:opacity-50 cursor-pointer"
        >
          {isSubmitting || saveMutation.isPending ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin" />
              Saving Account...
            </>
          ) : (
            <>
              <Save className="w-4 h-4" />
              {isEdit ? 'Save Changes' : 'Create Account'}
            </>
          )}
        </button>
      </div>
    </form>
  );
};

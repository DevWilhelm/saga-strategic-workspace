import React, { useState } from 'react';
import { X, Building2, UserCheck, Loader2, Sparkles } from 'lucide-react';
import type { AccountListItem, Tier } from '../../../types/account';
import { useSaveAccount } from '../hooks/useAccounts';
import { useQuery } from '@tanstack/react-query';
import { usersApi } from '../../../api/usersApi';
import { useAuth } from '../../../context/AuthContext';

interface MarkAccountInterviewedModalDialogProps {
  account: AccountListItem | null;
  isOpen: boolean;
  onClose: () => void;
  onSuccess?: (accountName: string) => void;
}

export const MarkAccountInterviewedModalDialog: React.FC<MarkAccountInterviewedModalDialogProps> = (props) => {
  if (!props.isOpen || !props.account) return null;
  return <MarkAccountInterviewedContent key={props.account.id} {...props} account={props.account} />;
};

const MarkAccountInterviewedContent: React.FC<
  MarkAccountInterviewedModalDialogProps & { account: AccountListItem }
> = ({ account, onClose, onSuccess }) => {
  const { user: currentUser } = useAuth();
  const saveAccountMutation = useSaveAccount();

  const [picId, setPicId] = useState<string>(account.ownerId || currentUser?.id || '');
  const [tier, setTier] = useState<Tier>(account.tier || 'TIER_2');
  const [meetingNote, setMeetingNote] = useState<string>('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Fetch users for PIC selection
  const { data: usersData, isLoading: isLoadingUsers } = useQuery({
    queryKey: ['users', 'options'],
    queryFn: () => usersApi.getUserOptions(),
    staleTime: 5 * 60 * 1000,
  });

  const users = usersData || [];

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!picId) {
      setErrorMsg('Please select a Person In Charge (PIC) to lead this account.');
      return;
    }

    try {
      const today = new Date().toISOString().slice(0, 10);
      await saveAccountMutation.mutateAsync({
        id: account.id,
        data: {
          stage: 'INTERVIEWED',
          ownerId: picId,
          tier,
          note: meetingNote
            ? `[Promoted to Interviewed on ${today}]: ${meetingNote}`
            : undefined,
        },
      });

      onSuccess?.(account.name);
      onClose();
    } catch (err: unknown) {
      console.error('Failed to promote account to interviewed:', err);
      const message =
        (err as { response?: { data?: { message?: string } } })?.response?.data?.message ||
        'Failed to transition account. Please check network and permissions.';
      setErrorMsg(message);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-in fade-in duration-200"
      role="dialog"
      aria-modal="true"
      aria-labelledby="promote-account-dialog-title"
    >
      <div
        style={{
          backgroundColor: 'var(--surface)',
          borderColor: 'var(--border)',
          color: 'var(--text)',
        }}
        className="relative w-full max-w-lg rounded-2xl border shadow-2xl overflow-hidden animate-in zoom-in-95 duration-200 flex flex-col max-h-[90vh]"
      >
        {/* Header */}
        <div className="flex items-center justify-between border-b px-6 py-4" style={{ borderColor: 'var(--border)' }}>
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-teal-500/10 text-teal-600 dark:text-teal-400">
              <Sparkles className="h-5 w-5" />
            </div>
            <div>
              <h2 id="promote-account-dialog-title" className="text-base font-bold text-slate-900 dark:text-slate-100">
                Mark as Interviewed Account
              </h2>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                Promote <strong className="font-semibold text-slate-800 dark:text-slate-200">{account.name}</strong> from Preliminary to Interviewed stage
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800 hover:text-slate-600 dark:hover:text-slate-200 transition"
            aria-label="Close dialog"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Content Form */}
        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto p-6 space-y-4">
          {errorMsg && (
            <div className="p-3 rounded-lg bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-900/50 text-xs text-red-600 dark:text-red-400 font-medium">
              {errorMsg}
            </div>
          )}

          {/* Quick Account Summary Banner */}
          <div
            style={{ backgroundColor: 'var(--table-header-bg)', borderColor: 'var(--border)' }}
            className="p-3.5 rounded-xl border flex flex-col sm:flex-row justify-between gap-2 text-xs"
          >
            <div>
              <span className="text-slate-500 dark:text-slate-400 block font-medium">Account Name</span>
              <span className="font-semibold text-slate-800 dark:text-slate-200 flex items-center gap-1.5 mt-0.5">
                <Building2 className="w-3.5 h-3.5 opacity-60" />
                {account.name}
              </span>
            </div>
            <div>
              <span className="text-slate-500 dark:text-slate-400 block font-medium">Service / Category</span>
              <span className="font-semibold text-slate-800 dark:text-slate-200 mt-0.5 block">
                {typeof account.businessLine === 'object' ? account.businessLine?.name : account.businessLine} ({account.categoryName})
              </span>
            </div>
            <div>
              <span className="text-slate-500 dark:text-slate-400 block font-medium">Country</span>
              <span className="font-semibold text-slate-800 dark:text-slate-200 mt-0.5 block">{account.country || '—'}</span>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {/* Assigned PIC */}
            <div>
              <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
                Assigned PIC (Lead Owner) <span className="text-red-500">*</span>
              </label>
              <select
                required
                value={picId}
                onChange={(e) => setPicId(e.target.value)}
                disabled={isLoadingUsers}
                style={{
                  backgroundColor: 'var(--background)',
                  borderColor: 'var(--border)',
                  color: 'var(--text)',
                }}
                className="w-full text-xs sm:text-sm px-3 py-2 rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20 cursor-pointer"
              >
                <option value="">Select Account PIC</option>
                {users.map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.name} ({u.code})
                  </option>
                ))}
              </select>
            </div>

            {/* Strategic Tier */}
            <div>
              <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
                Account Strategic Tier <span className="text-red-500">*</span>
              </label>
              <select
                required
                value={tier}
                onChange={(e) => setTier(e.target.value as Tier)}
                style={{
                  backgroundColor: 'var(--background)',
                  borderColor: 'var(--border)',
                  color: 'var(--text)',
                }}
                className="w-full text-xs sm:text-sm px-3 py-2 rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20 cursor-pointer"
              >
                <option value="TIER_1">Tier 1 (High Strategic Priority)</option>
                <option value="TIER_2">Tier 2 (Core Target)</option>
                <option value="TIER_3">Tier 3 (Standard Account)</option>
              </select>
            </div>
          </div>

          {/* Strategic Context Notes */}
          <div>
            <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
              Interview & Engagement Notes
            </label>
            <textarea
              rows={3}
              value={meetingNote}
              onChange={(e) => setMeetingNote(e.target.value)}
              placeholder="Record initial meeting insights, strategic priorities, deal potential, or next engagement milestones..."
              style={{
                backgroundColor: 'var(--background)',
                borderColor: 'var(--border)',
                color: 'var(--text)',
              }}
              className="w-full text-xs sm:text-sm p-3 rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20 leading-relaxed resize-none"
            />
          </div>

          {/* Actions */}
          <div className="flex items-center justify-end gap-3 pt-3 border-t" style={{ borderColor: 'var(--border)' }}>
            <button
              type="button"
              onClick={onClose}
              disabled={saveAccountMutation.isPending}
              style={{
                borderColor: 'var(--border)',
                backgroundColor: 'var(--surface)',
                color: 'var(--text)',
              }}
              className="px-4 py-2 rounded-lg border text-xs sm:text-sm font-medium hover:bg-slate-100 dark:hover:bg-slate-800 transition cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saveAccountMutation.isPending}
              style={{
                backgroundColor: 'var(--btn-primary)',
                color: 'var(--btn-primary-text)',
              }}
              className="inline-flex items-center gap-2 px-5 py-2 rounded-lg text-xs sm:text-sm font-semibold hover:opacity-90 transition cursor-pointer shadow-xs disabled:opacity-50"
            >
              {saveAccountMutation.isPending ? (
                <>
                  <Loader2 className="w-4 h-4 animate-spin" />
                  <span>Promoting...</span>
                </>
              ) : (
                <>
                  <UserCheck className="w-4 h-4" />
                  <span>Promote to Interviewed</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

import React, { useState } from 'react';
import { X, UserCheck, Flame, Loader2, Sparkles } from 'lucide-react';
import type { ContactListItem, RelationshipStatus } from '../../../types/contact';
import { RELATIONSHIP_STATUSES } from '../../../types/contact';
import { useUpdateContact } from '../hooks/useContacts';
import { useQuery } from '@tanstack/react-query';
import { usersApi } from '../../../api/usersApi';
import { useAuth } from '../../../context/AuthContext';
import { getTodayDateString } from '../utils/followUpHelpers';

interface MarkInterviewedModalDialogProps {
  contact: ContactListItem | null;
  isOpen: boolean;
  onClose: () => void;
  onSuccess?: (contactName: string) => void;
}

export const MarkInterviewedModalDialog: React.FC<MarkInterviewedModalDialogProps> = (props) => {
  if (!props.isOpen || !props.contact) return null;
  return <MarkInterviewedModalDialogContent key={props.contact.id} {...props} contact={props.contact} />;
};

const MarkInterviewedModalDialogContent: React.FC<MarkInterviewedModalDialogProps & { contact: ContactListItem }> = ({
  contact,
  onClose,
  onSuccess,
}) => {
  const { user: currentUser } = useAuth();
  const updateContactMutation = useUpdateContact();

  const [interviewDate, setInterviewDate] = useState<string>(getTodayDateString());
  const [picId, setPicId] = useState<string>(contact.ownerId || currentUser?.id || '');
  const [relationshipStatus, setRelationshipStatus] = useState<RelationshipStatus>(contact.relationshipStatus || 'WARM');
  const [meetingNote, setMeetingNote] = useState<string>('');
  const [nextStep, setNextStep] = useState<string>(contact.nextStep || '');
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
      setErrorMsg('Please select a Person In Charge (PIC) to lead this relationship.');
      return;
    }

    try {
      await updateContactMutation.mutateAsync({
        id: contact.id,
        data: {
          stage: 'INTERVIEWED',
          interviewDate: interviewDate || getTodayDateString(),
          ownerId: picId,
          relationshipStatus,
          note: meetingNote
            ? `${contact.note ? contact.note + '\n\n' : ''}[Interview on ${interviewDate}]: ${meetingNote}`
            : contact.note,
          nextStep: nextStep || contact.nextStep,
        },
      });

      onSuccess?.(contact.name);
      onClose();
    } catch (err: unknown) {
      console.error('Failed to promote contact to interviewed:', err);
      const message =
        (err as { response?: { data?: { message?: string } } })?.response?.data?.message ||
        'Failed to transition contact. Please check network and permissions.';
      setErrorMsg(message);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-in fade-in duration-200"
      role="dialog"
      aria-modal="true"
      aria-labelledby="promote-dialog-title"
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
              <h2 id="promote-dialog-title" className="text-base font-bold text-slate-900 dark:text-slate-100">
                Mark as Interviewed Contact
              </h2>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                Promote <strong className="font-semibold text-slate-800 dark:text-slate-200">{contact.name}</strong> from Preliminary to Interviewed stage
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

          {/* Quick Contact Summary Banner */}
          <div
            style={{ backgroundColor: 'var(--table-header-bg)', borderColor: 'var(--border)' }}
            className="p-3.5 rounded-xl border flex flex-col sm:flex-row justify-between gap-2 text-xs"
          >
            <div>
              <span className="text-slate-500 dark:text-slate-400 block font-medium">Company / Account</span>
              <span className="font-semibold text-slate-800 dark:text-slate-200">{contact.companyName || '—'}</span>
            </div>
            <div>
              <span className="text-slate-500 dark:text-slate-400 block font-medium">Target Role / Dept</span>
              <span className="font-semibold text-slate-800 dark:text-slate-200">
                {contact.targetRole || contact.department || '—'}
              </span>
            </div>
            <div>
              <span className="text-slate-500 dark:text-slate-400 block font-medium">Country</span>
              <span className="font-semibold text-slate-800 dark:text-slate-200">{contact.country || '—'}</span>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {/* Interview Date */}
            <div>
              <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
                Interview / Meeting Date <span className="text-red-500">*</span>
              </label>
              <div className="relative">
                <input
                  type="date"
                  required
                  value={interviewDate}
                  onChange={(e) => setInterviewDate(e.target.value)}
                  style={{
                    backgroundColor: 'var(--background)',
                    borderColor: 'var(--border)',
                    color: 'var(--text)',
                  }}
                  className="w-full text-xs sm:text-sm px-3 py-2 rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20"
                />
              </div>
            </div>

            {/* Assigned PIC */}
            <div>
              <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
                Assigned PIC (Person in Charge) <span className="text-red-500">*</span>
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
                <option value="">Select Lead PIC</option>
                {users.map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.name} ({u.code})
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Relationship Status */}
          <div>
            <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--text)' }}>
              Initial Relationship Temperature
            </label>
            <div className="grid grid-cols-3 gap-2">
              {RELATIONSHIP_STATUSES.map((status) => {
                const isSelected = relationshipStatus === status;
                const activeColors =
                  status === 'HOT'
                    ? 'border-red-500 bg-red-50 text-red-700 dark:bg-red-950/30 dark:text-red-400 font-bold'
                    : status === 'WARM'
                    ? 'border-amber-500 bg-amber-50 text-amber-700 dark:bg-amber-950/30 dark:text-amber-400 font-bold'
                    : 'border-blue-500 bg-blue-50 text-blue-700 dark:bg-blue-950/30 dark:text-blue-400 font-bold';

                return (
                  <button
                    key={status}
                    type="button"
                    onClick={() => setRelationshipStatus(status)}
                    style={{ borderColor: isSelected ? undefined : 'var(--border)' }}
                    className={`py-2 px-3 rounded-lg border text-xs text-center transition-all cursor-pointer flex items-center justify-center gap-1.5 ${
                      isSelected ? activeColors : 'hover:bg-slate-50 dark:hover:bg-slate-800'
                    }`}
                  >
                    <Flame
                      className={`w-3.5 h-3.5 ${
                        status === 'HOT' ? 'text-red-500' : status === 'WARM' ? 'text-amber-500' : 'text-blue-500'
                      }`}
                    />
                    <span>{status}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Interview Discussion Notes */}
          <div>
            <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
              Interview Notes & Key Insights
            </label>
            <textarea
              rows={3}
              value={meetingNote}
              onChange={(e) => setMeetingNote(e.target.value)}
              placeholder="Record strategic discussion points, client interest, decision-making dynamics..."
              style={{
                backgroundColor: 'var(--background)',
                borderColor: 'var(--border)',
                color: 'var(--text)',
              }}
              className="w-full text-xs sm:text-sm p-3 rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20 leading-relaxed resize-none"
            />
          </div>

          {/* Next Step */}
          <div>
            <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--text)' }}>
              Immediate Next Step
            </label>
            <input
              type="text"
              value={nextStep}
              onChange={(e) => setNextStep(e.target.value)}
              placeholder="e.g., Deliver revised fee proposal, schedule partner pitch..."
              style={{
                backgroundColor: 'var(--background)',
                borderColor: 'var(--border)',
                color: 'var(--text)',
              }}
              className="w-full text-xs sm:text-sm px-3 py-2 rounded-lg border outline-none focus:ring-2 focus:ring-teal-500/20"
            />
          </div>

          {/* Actions */}
          <div className="flex items-center justify-end gap-3 pt-3 border-t" style={{ borderColor: 'var(--border)' }}>
            <button
              type="button"
              onClick={onClose}
              disabled={updateContactMutation.isPending}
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
              disabled={updateContactMutation.isPending}
              style={{
                backgroundColor: 'var(--btn-primary)',
                color: 'var(--btn-primary-text)',
              }}
              className="inline-flex items-center gap-2 px-5 py-2 rounded-lg text-xs sm:text-sm font-semibold hover:opacity-90 transition cursor-pointer shadow-xs disabled:opacity-50"
            >
              {updateContactMutation.isPending ? (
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

import React, { useState } from 'react';
import { ConfirmDialog } from '../../../components/common/ConfirmDialog';
import { getApiErrorInfo } from '../../../api/errors';
import { useDeleteAccount } from '../hooks/useAccounts';

interface DeleteAccountDialogProps {
  account: { id: string; name: string };
  onClose: () => void;
  onDeleted: (name: string) => void;
}

// Asks first. If the account still has contacts or deals, the API refuses and
// the dialog explains why instead.
export const DeleteAccountDialog: React.FC<DeleteAccountDialogProps> = ({ account, onClose, onDeleted }) => {
  const deleteAccount = useDeleteAccount();
  const [blockedReason, setBlockedReason] = useState<string | null>(null);

  if (blockedReason) {
    return (
      <ConfirmDialog
        isOpen
        title="Can't delete this account"
        message={blockedReason}
        confirmLabel="OK"
        onConfirm={onClose}
        onClose={onClose}
      />
    );
  }

  return (
    <ConfirmDialog
      isOpen
      title="Delete account?"
      message={`${account.name} will be permanently deleted, along with its notes. Files linked to it are kept but no longer linked. This can't be undone.`}
      confirmLabel="Delete Account"
      isDestructive
      isLoading={deleteAccount.isPending}
      onConfirm={() =>
        deleteAccount.mutate(account.id, {
          onSuccess: () => onDeleted(account.name),
          onError: (error) => setBlockedReason(getApiErrorInfo(error).message),
        })
      }
      onClose={onClose}
    />
  );
};

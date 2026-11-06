import React from 'react';
import { MarkInterviewedModalDialog } from '../../contacts/components/MarkInterviewedModalDialog';
import { useContact } from '../../contacts/hooks/useContacts';

interface FaInterviewPromptProps {
  contactId: string;
  onClose: () => void;
  onMarked: (contactName: string) => void;
}

// An FA deal reached Meeting: offer to mark its contact as interviewed.
export const FaInterviewPrompt: React.FC<FaInterviewPromptProps> = ({ contactId, onClose, onMarked }) => {
  const { data: contact } = useContact(contactId);
  return <MarkInterviewedModalDialog contact={contact ?? null} isOpen onClose={onClose} onSuccess={onMarked} />;
};

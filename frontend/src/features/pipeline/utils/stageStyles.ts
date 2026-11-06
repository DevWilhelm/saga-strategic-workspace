import type { OpportunityStage } from '../../../types/opportunity';

// Stage colors from the CRM color code: open stages move teal → blue → amber,
// Won is green, Lost is neutral.
export const STAGE_STYLES: Record<OpportunityStage, { badge: string; accent: string }> = {
  OUTREACH: { badge: 'bg-[var(--table-header-bg)] text-[var(--text)]', accent: 'border-t-[var(--text-secondary)]' },
  CALL_SETUP: { badge: 'bg-[var(--tag-bg)] text-[var(--tag-text)]', accent: 'border-t-[var(--btn-primary)]' },
  MEETING: { badge: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]', accent: 'border-t-[var(--status-info-text)]' },
  QUALIFIED: { badge: 'bg-[var(--tag-bg)] text-[var(--tag-text)]', accent: 'border-t-[var(--btn-primary)]' },
  PROPOSAL: { badge: 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]', accent: 'border-t-[var(--status-info-text)]' },
  NEGOTIATION: {
    badge: 'bg-[var(--status-warning-bg)] text-[var(--status-warning-text)]',
    accent: 'border-t-[var(--status-warning-text)]',
  },
  WON: { badge: 'bg-[var(--status-success-bg)] text-[var(--status-success-text)]', accent: 'border-t-[var(--status-success-text)]' },
  LOST: { badge: 'bg-[var(--table-header-bg)] text-[var(--text-secondary)]', accent: 'border-t-[var(--border)]' },
};

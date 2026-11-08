import type { SortState } from './common';
import type { ContactStage, FollowUp } from './contact';

// Where an open follow-up's due date falls relative to today, or 'done'.
export type FollowUpState = 'overdue' | 'today' | 'week' | 'upcoming' | 'done';

// A follow-up as the Follow-ups page sees it: Bside's FollowUp (ERD fields plus
// isDone / doneDate / resultNote) with names for display and the contact's
// owner, which decides who may manage it (followup.manage).
export interface FollowUpRecord extends FollowUp {
  contactName: string;
  companyId: string | null;
  companyName: string | null;
  ownerName: string;
  contactOwnerId: string;
  contactOwnerManagerId: string | null;
  state: FollowUpState;
}

export interface FollowUpListParams {
  q?: string;
  state?: FollowUpState; // omitted: all open follow-ups
  ownerId?: string; // 'me' or a user id; omitted for everyone
  page: number; // 0-based
  size: number;
  sort?: SortState;
}

// 'all' counts open follow-ups only; 'done' counts completed ones.
export type FollowUpCounts = Record<FollowUpState | 'all', number>;

export interface ContactOption {
  id: string;
  name: string;
  companyId: string | null;
  companyName: string | null;
  companyStatus?: 'ACTIVE' | 'INACTIVE'; // no deals on an inactive account
  stage: ContactStage; // only INTERVIEWED contacts can start a pipeline deal
  ownerId: string;
  ownerManagerId: string | null;
}

export const FOLLOW_UP_ACTION_MAX = 200;
export const FOLLOW_UP_REMARK_MAX = 1000;
export const FOLLOW_UP_PERIOD_MAX = 365;

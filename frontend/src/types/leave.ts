// Leave requests (SPEC.md, "Leave Requests"). Mirrors the backend's /api/leave responses.

export const LEAVE_TYPES = ['PERSONAL', 'ANNUAL', 'SICK'] as const;
export type LeaveType = (typeof LEAVE_TYPES)[number];

// PENDING waits for the first approver, PENDING_FINAL for the final approver (SPEC.md, section 9).
export const LEAVE_STATUSES = ['PENDING', 'PENDING_FINAL', 'APPROVED', 'REJECTED', 'CANCELLED', 'RECORDED'] as const;
export type LeaveStatus = (typeof LEAVE_STATUSES)[number];

export const PARTS_OF_DAY = ['FULL', 'MORNING', 'AFTERNOON'] as const;
export type PartOfDay = (typeof PARTS_OF_DAY)[number];

export const EMPLOYMENT_TYPES = ['EMPLOYEE', 'INTERN'] as const;
export type EmploymentType = (typeof EMPLOYMENT_TYPES)[number];

export interface LeaveTypeBalance {
  leaveType: LeaveType;
  /** null for Sick Leave, which has no limit. */
  entitlement: number | null;
  taken: number;
  pending: number;
  remaining: number | null;
}

export interface LeaveBalance {
  year: number;
  userId: string;
  userName: string;
  employmentType: EmploymentType | null;
  startDate: string | null;
  probationEndDate: string | null;
  /** false until an admin sets the employment type and start date. */
  profileComplete: boolean;
  annualEligibleFrom: string | null;
  balances: LeaveTypeBalance[];
}

export interface LeaveRequest {
  id: string;
  userId: string;
  userName: string;
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  partOfDay: PartOfDay;
  workingDays: number;
  reason: string | null;
  status: LeaveStatus;
  /** The first approval (section 9). approver* below hold the final approval or a rejection. */
  firstApproverId: string | null;
  firstApproverName: string | null;
  firstDecidedAt: string | null;
  firstDecisionNote: string | null;
  approverId: string | null;
  approverName: string | null;
  decidedAt: string | null;
  decisionNote: string | null;
  attachmentFileId: string | null;
  createdAt: string;
  /** Who must decide next; null once decided. */
  waitingForName: string | null;
  canCancel: boolean;
  canDecide: boolean;
}

export interface ApplyLeaveDTO {
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  partOfDay: PartOfDay;
  reason?: string | null;
  attachmentFileId?: string | null;
}

export interface PublicHoliday {
  id: string;
  date: string;
  name: string;
}

export interface LeavePreview {
  workingDays: number;
  holidaysInRange: PublicHoliday[];
  remainingBefore: number | null;
  remainingAfter: number | null;
  warnings: string[];
  errors: Array<{ field: string; message: string }>;
}

export interface LeaveCalendarEntry {
  requestId: string;
  userId: string;
  userName: string;
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  partOfDay: PartOfDay;
  status: LeaveStatus;
}

export interface LeaveReportRow {
  userId: string;
  name: string;
  employmentType: EmploymentType | null;
  startDate: string | null;
  personalEntitlement: number;
  personalTaken: number;
  personalPending: number;
  personalRemaining: number;
  annualEligibleFrom: string | null;
  annualEntitlement: number;
  annualTaken: number;
  annualPending: number;
  annualRemaining: number;
  sickTaken: number;
}

export interface LeaveSettings {
  personalDays: number;
  annualDays: number;
  annualWaitMonthsAfterProbation: number;
  noticeWorkingDays: number;
  sickBackdateDays: number;
  /** Empty means the default approver email from the server's settings. */
  firstApproverId: string | null;
  firstApproverName?: string | null;
  finalApproverId: string | null;
  finalApproverName?: string | null;
}

export type ApprovalStep = 'FIRST' | 'FINAL';

export interface ApproverStatus {
  pending: number;
  /** Which step the signed-in person approves, or null if they aren't a leave approver. */
  approverStep: ApprovalStep | null;
}

export type LeaveScope = 'mine' | 'team' | 'approvals' | 'all';

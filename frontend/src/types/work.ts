// Work Plan (SPEC.md, section 12). Mirrors /api/work.

export type WorkProjectStatus = 'ACTIVE' | 'ON_HOLD' | 'CLOSED';
export const TASK_STATUSES = ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE', 'BLOCKED'] as const;
export type WorkTaskStatus = (typeof TASK_STATUSES)[number];
export type UpdateItemKind = 'DONE' | 'NEXT';
export type LeaveTypeCode = 'PERSONAL' | 'ANNUAL' | 'SICK';
export type PartOfDayCode = 'FULL' | 'MORNING' | 'AFTERNOON';

export interface PersonRef {
  id: string;
  name: string;
}

export interface ProjectRef {
  id: string;
  name: string;
  code: string;
  status: WorkProjectStatus;
}

export interface LeaveNote {
  type: LeaveTypeCode;
  part: PartOfDayCode;
}

export interface UpdateLine {
  id: string;
  text: string;
  project: ProjectRef | null;
  taskId: string | null;
  taskTitle: string | null;
  taskStatus: WorkTaskStatus | null;
}

export interface DailyUpdate {
  id: string;
  date: string;
  done: UpdateLine[];
  next: UpdateLine[];
  blockers: string | null;
  edited: boolean;
  imported: boolean;
  updatedAt: string;
}

export interface MyDay {
  date: string;
  workingDay: boolean;
  holidayName: string | null;
  leave: LeaveNote | null;
  update: DailyUpdate | null;
  previous: DailyUpdate | null;
}

/** A line being edited on My Day. */
export interface LineInput {
  text: string;
  projectId: string | null;
  taskId: string | null;
}

export interface DailyUpdateInput {
  done: LineInput[];
  next: LineInput[];
  blockers: string;
}

export type CallStatus = 'UPDATED' | 'NOT_UPDATED' | 'ON_LEAVE';

export interface CallPerson {
  person: PersonRef;
  status: CallStatus;
  leave: LeaveNote | null;
  update: DailyUpdate | null;
}

export interface DailyCall {
  date: string;
  workingDay: boolean;
  holidayName: string | null;
  people: CallPerson[];
  previousWorkingDay: string | null;
  nextWorkingDay: string | null;
}

export interface GridCell {
  date: string;
  done: UpdateLine[];
  next: UpdateLine[];
  blockers: string | null;
  leave: LeaveNote | null;
}

export interface Grid {
  from: string;
  to: string;
  days: { date: string; holidayName: string | null }[];
  rows: { person: PersonRef; cells: GridCell[] }[];
}

export interface UpdateLineResult {
  id: string;
  date: string;
  person: PersonRef;
  kind: UpdateItemKind;
  text: string;
  project: ProjectRef | null;
  taskId: string | null;
  taskTitle: string | null;
}

export interface WorkTask {
  id: string;
  title: string;
  notes: string | null;
  project: ProjectRef | null;
  assignee: PersonRef;
  reviewer: PersonRef | null;
  createdBy: PersonRef;
  dueDate: string | null;
  status: WorkTaskStatus;
  urgent: boolean;
  doneAt: string | null;
  createdAt: string;
  updatedAt: string;
  overdue: boolean;
  canEdit: boolean;
  canDelete: boolean;
}

export interface WorkTaskDetail {
  task: WorkTask;
  mentions: UpdateLineResult[];
}

export interface WorkTaskInput {
  title: string;
  notes: string;
  projectId: string | null;
  assigneeId: string | null;
  reviewerId: string | null;
  dueDate: string | null;
  status: WorkTaskStatus;
  urgent: boolean;
}

export type TaskDue = 'overdue' | 'today' | 'week' | 'none';

export interface TaskSearch {
  q?: string;
  mine?: boolean;
  assigneeId?: string;
  reviewerId?: string;
  projectId?: string;
  status?: WorkTaskStatus[];
  due?: TaskDue;
  urgent?: boolean;
  page: number;
  size: number;
}

export interface TaskCount {
  overdue: number;
  dueToday: number;
  open: number;
}

export interface WorkProject {
  id: string;
  name: string;
  code: string;
  clientName: string | null;
  accountId: string | null;
  accountName: string | null;
  status: WorkProjectStatus;
  lead: PersonRef | null;
  description: string | null;
  taskCounts: Record<WorkTaskStatus, number>;
  openTasks: number;
  overdueTasks: number;
  lastActivity: string | null;
  canEdit: boolean;
}

export interface WorkProjectInput {
  name: string;
  code: string;
  clientName: string;
  accountId: string | null;
  status: WorkProjectStatus;
  leadId: string | null;
  description: string;
}

export interface CallMember {
  userId: string;
  name: string;
  included: boolean;
  crmAccess: boolean;
}

export interface ImportPreview {
  sheets: string[];
  from: string | null;
  to: string | null;
  days: number;
  cells: number;
  people: { name: string; cells: number; suggestedUserId: string | null; suggestedUserName: string | null }[];
}

export interface ImportResult {
  updatesCreated: number;
  lines: number;
  skippedExisting: number;
  skippedUnmapped: number;
}

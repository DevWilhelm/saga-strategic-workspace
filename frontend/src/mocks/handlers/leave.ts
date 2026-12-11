import { http, HttpResponse, delay } from 'msw';
import { mockStore } from '../store';
import { addDaysISO, todayISO } from '../../utils/dates';
import type { User } from '../../types/user';
import type {
  ApplyLeaveDTO,
  LeaveBalance,
  LeaveCalendarEntry,
  LeavePreview,
  LeaveReportRow,
  LeaveRequest,
  LeaveSettings,
  LeaveStatus,
  LeaveType,
  PublicHoliday,
} from '../../types/leave';

// Mock of /api/leave with the same rules as the backend (SPEC.md, "Leave Requests"), kept in memory.
// Two-step approval (section 9): in mock mode Ploy (usr-ploy) approves first and Alex (usr-super) gives the
// final approval, until changed on Leave Settings.

type Stored = Omit<
  LeaveRequest,
  'canCancel' | 'canDecide' | 'userName' | 'approverName' | 'firstApproverName' | 'waitingForName'
>;
type NumericSettings = Omit<LeaveSettings, 'firstApproverId' | 'firstApproverName' | 'finalApproverId' | 'finalApproverName'>;

const DEFAULT_SETTINGS: NumericSettings = {
  personalDays: 3,
  annualDays: 6,
  annualWaitMonthsAfterProbation: 6,
  noticeWorkingDays: 3,
  sickBackdateDays: 30,
};

const year = new Date().getFullYear();
const SEED_HOLIDAYS: PublicHoliday[] = [
  { id: 'hol-1', date: `${year}-01-01`, name: "New Year's Day" },
  { id: 'hol-2', date: `${year}-04-13`, name: 'Songkran' },
  { id: 'hol-3', date: `${year}-04-14`, name: 'Songkran' },
  { id: 'hol-4', date: `${year}-04-15`, name: 'Songkran' },
  { id: 'hol-5', date: `${year}-12-31`, name: "New Year's Eve" },
];

const DEFAULT_APPROVERS = { first: 'usr-ploy', final: 'usr-super' };

const state = {
  settings: { ...DEFAULT_SETTINGS },
  approvers: { ...DEFAULT_APPROVERS },
  holidays: SEED_HOLIDAYS.map((h) => ({ ...h })),
  requests: [] as Stored[],
};

// Tests call this so each test starts empty.
export const resetLeaveStore = () => {
  state.settings = { ...DEFAULT_SETTINGS };
  state.approvers = { ...DEFAULT_APPROVERS };
  state.holidays = SEED_HOLIDAYS.map((h) => ({ ...h }));
  state.requests = [];
};

const HOLDS_DAYS: LeaveStatus[] = ['PENDING', 'PENDING_FINAL', 'APPROVED', 'RECORDED'];
const WAITING: LeaveStatus[] = ['PENDING', 'PENDING_FINAL'];

const userById = (id: string | null) => (id ? mockStore.users.find((u) => u.id === id) : undefined);
const activeApprover = (step: 'first' | 'final') => {
  const u = userById(state.approvers[step]);
  return u && u.status === 'ACTIVE' ? u : undefined;
};
const LABEL: Record<LeaveType, string> = { PERSONAL: 'Personal Leave', ANNUAL: 'Annual Leave', SICK: 'Sick Leave' };

const fmt = (iso: string) =>
  new Date(`${iso}T00:00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
const num = (n: number) => String(Number(n));
const err = (status: number, message: string, errors?: Array<{ field: string; message: string }>) =>
  HttpResponse.json({ status, message, ...(errors ? { errors } : {}) }, { status });

// Mock users have no employment details unless an admin sets them; give everyone a sensible default.
const profile = (u: User) => ({
  employmentType: u.employmentType ?? 'EMPLOYEE',
  startDate: u.startDate ?? '2025-01-06',
  probationEndDate: u.employmentType ? (u.probationEndDate ?? null) : '2025-04-05',
});

const addMonths = (iso: string, months: number) => {
  const d = new Date(`${iso}T00:00:00`);
  d.setMonth(d.getMonth() + months);
  return d.toISOString().slice(0, 10);
};

const annualFrom = (u: User) => {
  const p = profile(u);
  if (p.employmentType === 'INTERN') return null;
  const from = p.probationEndDate ? addDaysISO(p.probationEndDate, 1) : p.startDate;
  return addMonths(from, state.settings.annualWaitMonthsAfterProbation);
};

const isWorking = (iso: string) => {
  const day = new Date(`${iso}T00:00:00`).getDay();
  return day !== 0 && day !== 6 && !state.holidays.some((h) => h.date === iso);
};

const workingDays = (start: string, end: string, part: string) => {
  let count = 0;
  for (let d = start; d <= end; d = addDaysISO(d, 1)) if (isWorking(d)) count++;
  return count === 1 && part !== 'FULL' ? 0.5 : count;
};

const entitlement = (u: User, type: LeaveType, y: number) => {
  const p = profile(u);
  if (Number(p.startDate.slice(0, 4)) > y) return 0;
  if (type === 'PERSONAL') return state.settings.personalDays;
  if (type === 'ANNUAL') {
    const from = annualFrom(u);
    return from && Number(from.slice(0, 4)) <= y ? state.settings.annualDays : 0;
  }
  return 0;
};

const sum = (userId: string, type: LeaveType, y: number, statuses: LeaveStatus[]) =>
  state.requests
    .filter((r) => r.userId === userId && r.leaveType === type && statuses.includes(r.status) && r.startDate.startsWith(String(y)))
    .reduce((t, r) => t + r.workingDays, 0);

// Only the approver for the request's current step decides, never on their own leave.
const canDecide = (actor: User, r: Stored) => {
  if (r.userId === actor.id) return false;
  if (r.status === 'PENDING') return activeApprover('first')?.id === actor.id;
  if (r.status === 'PENDING_FINAL') return activeApprover('final')?.id === actor.id;
  return false;
};

// The applicant can cancel while waiting (and recorded sick leave), never after final approval;
// after final approval only the final approver can.
const canCancel = (actor: User, r: Stored) => {
  if (r.userId === actor.id) return WAITING.includes(r.status) || r.status === 'RECORDED';
  return r.status === 'APPROVED' && activeApprover('final')?.id === actor.id;
};

const toResponse = (r: Stored, actor: User): LeaveRequest => ({
  ...r,
  userName: userById(r.userId)?.name ?? 'Unknown',
  firstApproverName: userById(r.firstApproverId)?.name ?? null,
  approverName: userById(r.approverId)?.name ?? null,
  waitingForName:
    r.status === 'PENDING' ? activeApprover('first')?.name ?? null : r.status === 'PENDING_FINAL' ? activeApprover('final')?.name ?? null : null,
  canCancel: canCancel(actor, r),
  canDecide: canDecide(actor, r),
});

const check = (dto: ApplyLeaveDTO, u: User): LeavePreview => {
  const errors: LeavePreview['errors'] = [];
  const warnings: string[] = [];
  const result: LeavePreview = { workingDays: 0, holidaysInRange: [], remainingBefore: null, remainingAfter: null, warnings, errors };
  const today = todayISO();
  const { leaveType: type, startDate: start, endDate: end } = dto;
  const part = dto.partOfDay ?? 'FULL';
  if (!start || !end || !type) {
    errors.push({ field: 'startDate', message: 'Choose the first and last day of leave.' });
    return result;
  }
  if (end < start) {
    errors.push({ field: 'endDate', message: "The last day can't be before the first day." });
    return result;
  }
  if (start.slice(0, 4) !== end.slice(0, 4)) {
    errors.push({ field: 'endDate', message: 'Please split leave over New Year into two requests.' });
    return result;
  }
  if (part !== 'FULL' && start !== end) {
    errors.push({ field: 'partOfDay', message: 'A half day is only possible when the first and last day are the same.' });
    return result;
  }
  result.holidaysInRange = state.holidays.filter((h) => h.date >= start && h.date <= end);
  result.workingDays = workingDays(start, end, part);
  if (result.workingDays === 0) errors.push({ field: 'endDate', message: 'These dates have no working days.' });

  const p = profile(u);
  if (start < p.startDate) errors.push({ field: 'startDate', message: `Leave can't start before your start date, ${fmt(p.startDate)}.` });
  if (type === 'SICK') {
    if (start < addDaysISO(today, -state.settings.sickBackdateDays)) {
      errors.push({ field: 'startDate', message: `Sick Leave can be recorded up to ${state.settings.sickBackdateDays} days back.` });
    }
  } else if (start < today) {
    errors.push({ field: 'startDate', message: "Personal and Annual Leave can't start in the past." });
  }
  if (type === 'ANNUAL') {
    const from = annualFrom(u);
    if (!from) errors.push({ field: 'leaveType', message: "Annual Leave isn't available for interns." });
    else if (start < from) errors.push({ field: 'startDate', message: `Annual Leave is available from ${fmt(from)}.` });
  }
  if (type !== 'SICK' && (!activeApprover('first') || !activeApprover('final'))) {
    errors.push({ field: 'form', message: "Leave approvers aren't set up yet. Ask a Super Admin." });
  }
  if (type === 'PERSONAL' && !dto.reason?.trim()) errors.push({ field: 'reason', message: 'Please give a reason for Personal Leave.' });

  const clash = state.requests.find(
    (r) =>
      r.userId === u.id &&
      HOLDS_DAYS.includes(r.status) &&
      r.startDate <= end &&
      r.endDate >= start &&
      !(start === end && r.startDate === r.endDate && part !== 'FULL' && r.partOfDay !== 'FULL' && part !== r.partOfDay)
  );
  if (clash) errors.push({ field: 'startDate', message: `You already have leave on ${fmt(clash.startDate > start ? clash.startDate : start)}.` });

  if (type !== 'SICK') {
    const y = Number(start.slice(0, 4));
    const remaining = entitlement(u, type, y) - sum(u.id, type, y, ['APPROVED', 'RECORDED', 'PENDING', 'PENDING_FINAL']);
    result.remainingBefore = remaining;
    result.remainingAfter = remaining - result.workingDays;
    const allowed = type !== 'ANNUAL' || profile(u).employmentType !== 'INTERN';
    if (allowed && result.workingDays > 0 && result.workingDays > remaining) {
      errors.push({
        field: 'form',
        message: `You have ${num(Math.max(remaining, 0))} ${LABEL[type]} days left this year; this request needs ${num(result.workingDays)}.`,
      });
    }
    let notice = 0;
    for (let d = addDaysISO(today, 1); d < start; d = addDaysISO(d, 1)) if (isWorking(d)) notice++;
    if (start >= today && notice < state.settings.noticeWorkingDays) {
      warnings.push(
        `Personal and Annual Leave should be requested at least ${state.settings.noticeWorkingDays} working days ahead. You can still submit; your manager will decide.`
      );
    }
  }
  return result;
};

const balanceOf = (u: User, y: number): LeaveBalance => {
  const p = profile(u);
  const typeBalance = (type: LeaveType) => {
    const taken = sum(u.id, type, y, ['APPROVED', 'RECORDED']);
    const pending = sum(u.id, type, y, WAITING);
    if (type === 'SICK') return { leaveType: type, entitlement: null, taken, pending, remaining: null };
    const ent = entitlement(u, type, y);
    return { leaveType: type, entitlement: ent, taken, pending, remaining: ent - taken - pending };
  };
  return {
    year: y,
    userId: u.id,
    userName: u.name,
    employmentType: p.employmentType,
    startDate: p.startDate,
    probationEndDate: p.probationEndDate,
    profileComplete: true,
    annualEligibleFrom: annualFrom(u),
    balances: [typeBalance('PERSONAL'), typeBalance('ANNUAL'), typeBalance('SICK')],
  };
};

const decide = async (id: string, decision: 'APPROVED' | 'REJECTED', request: Request) => {
  await delay(150);
  const actor = mockStore.getCurrentMockUser();
  const r = state.requests.find((x) => x.id === id);
  if (!r) return err(404, 'Leave request not found.');
  if (r.userId === actor.id) return err(403, "You can't approve or reject your own leave.");
  if (!WAITING.includes(r.status)) return err(409, `This request is already ${r.status.toLowerCase()}.`);
  if (!canDecide(actor, r)) {
    const step = r.status === 'PENDING_FINAL' ? 'final' : 'first';
    const who = activeApprover(step)?.name;
    return err(403, `This request is waiting for the ${step} approver${who ? `, ${who}` : ''}.`);
  }
  const body = (await request.json().catch(() => ({}))) as { note?: string | null };
  const note = body.note?.trim() || null;
  const now = new Date().toISOString();
  if (decision === 'REJECTED') {
    if (!note) return err(400, 'Please give a reason for rejecting.', [{ field: 'note', message: 'Please give a reason for rejecting.' }]);
    Object.assign(r, { status: 'REJECTED', approverId: actor.id, decidedAt: now, decisionNote: note });
  } else {
    const finalStep = r.status === 'PENDING_FINAL' || r.userId === activeApprover('final')?.id;
    if (r.status === 'PENDING') Object.assign(r, { firstApproverId: actor.id, firstDecidedAt: now, firstDecisionNote: note });
    if (finalStep) Object.assign(r, { status: 'APPROVED', approverId: actor.id, decidedAt: now, decisionNote: note });
    else r.status = 'PENDING_FINAL';
  }
  return HttpResponse.json(toResponse(r, actor));
};

const settingsResponse = (): LeaveSettings => ({
  ...state.settings,
  firstApproverId: activeApprover('first')?.id ?? null,
  firstApproverName: activeApprover('first')?.name ?? null,
  finalApproverId: activeApprover('final')?.id ?? null,
  finalApproverName: activeApprover('final')?.name ?? null,
});

const requireSuperAdmin = (message: string) =>
  mockStore.getCurrentMockUser().role === 'SUPER_ADMIN' ? null : err(403, message);

export const leaveHandlers = [
  http.get('*/api/leave/balances', async ({ request }) => {
    await delay(100);
    const url = new URL(request.url);
    const actor = mockStore.getCurrentMockUser();
    const userId = url.searchParams.get('userId');
    const user = userId ? mockStore.users.find((u) => u.id === userId) : actor;
    if (!user) return err(404, 'User not found.');
    const isApprover = [activeApprover('first')?.id, activeApprover('final')?.id].includes(actor.id);
    const canSee = actor.role === 'SUPER_ADMIN' || (actor.role === 'ADMIN' && user.managerId === actor.id) || isApprover;
    if (user.id !== actor.id && !canSee) return err(403, "You can only see your own leave, or your team's.");
    return HttpResponse.json(balanceOf(user, Number(url.searchParams.get('year')) || year));
  }),

  http.get('*/api/leave/requests', async ({ request }) => {
    await delay(120);
    const url = new URL(request.url);
    const actor = mockStore.getCurrentMockUser();
    const scope = url.searchParams.get('scope') || 'mine';
    const status = url.searchParams.get('status');
    const y = String(Number(url.searchParams.get('year')) || year);
    if (scope === 'all' && actor.role !== 'SUPER_ADMIN') return err(403, "Only Super Admins can see everyone's leave.");
    const visible = state.requests.filter((r) => {
      if (scope === 'mine') return r.userId === actor.id;
      if (scope === 'approvals')
        return (
          r.userId !== actor.id &&
          (canDecide(actor, r) || r.firstApproverId === actor.id || r.approverId === actor.id)
        );
      if (scope === 'team')
        return actor.role === 'SUPER_ADMIN'
          ? r.userId !== actor.id
          : mockStore.users.find((u) => u.id === r.userId)?.managerId === actor.id;
      return true;
    });
    const rows = visible
      .filter((r) => r.startDate.startsWith(y) && (!status || r.status === status))
      .sort((a, b) => (status && WAITING.includes(status as LeaveStatus) ? a.createdAt.localeCompare(b.createdAt) : b.startDate.localeCompare(a.startDate)))
      .map((r) => toResponse(r, actor));
    return HttpResponse.json(rows);
  }),

  http.post('*/api/leave/requests/preview', async ({ request }) => {
    await delay(80);
    const dto = (await request.json()) as ApplyLeaveDTO;
    return HttpResponse.json(check(dto, mockStore.getCurrentMockUser()));
  }),

  http.post('*/api/leave/requests', async ({ request }) => {
    await delay(200);
    const actor = mockStore.getCurrentMockUser();
    const dto = (await request.json()) as ApplyLeaveDTO;
    const result = check(dto, actor);
    if (result.errors.length) return err(400, result.errors[0].message, result.errors);
    const stored: Stored = {
      id: `leave-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
      userId: actor.id,
      leaveType: dto.leaveType,
      startDate: dto.startDate,
      endDate: dto.endDate,
      partOfDay: dto.partOfDay ?? 'FULL',
      workingDays: result.workingDays,
      reason: dto.reason?.trim() || null,
      // The first approver's own leave skips straight to the final approver.
      status: dto.leaveType === 'SICK' ? 'RECORDED' : activeApprover('first')?.id === actor.id ? 'PENDING_FINAL' : 'PENDING',
      firstApproverId: null,
      firstDecidedAt: null,
      firstDecisionNote: null,
      approverId: null,
      decidedAt: null,
      decisionNote: null,
      attachmentFileId: dto.attachmentFileId ?? null,
      createdAt: new Date().toISOString(),
    };
    state.requests.push(stored);
    return HttpResponse.json(toResponse(stored, actor), { status: 201 });
  }),

  http.post('*/api/leave/requests/:id/approve', ({ params, request }) => decide(String(params.id), 'APPROVED', request)),
  http.post('*/api/leave/requests/:id/reject', ({ params, request }) => decide(String(params.id), 'REJECTED', request)),

  http.post('*/api/leave/requests/:id/cancel', async ({ params }) => {
    await delay(150);
    const actor = mockStore.getCurrentMockUser();
    const r = state.requests.find((x) => x.id === params.id);
    if (!r) return err(404, 'Leave request not found.');
    if (r.status === 'REJECTED' || r.status === 'CANCELLED') return err(409, `This request is already ${r.status.toLowerCase()}.`);
    if (!canCancel(actor, r)) {
      return err(
        403,
        r.userId === actor.id
          ? `This leave has had final approval, so it can't be cancelled. Ask ${activeApprover('final')?.name ?? 'the final approver'} if your plans change.`
          : `Only the person who applied, or ${activeApprover('final')?.name ?? 'the final approver'} after final approval, can cancel this request.`
      );
    }
    r.status = 'CANCELLED';
    return HttpResponse.json(toResponse(r, actor));
  }),

  http.get('*/api/leave/approvals/count', async () => {
    const actor = mockStore.getCurrentMockUser();
    const approverStep =
      activeApprover('first')?.id === actor.id ? 'FIRST' : activeApprover('final')?.id === actor.id ? 'FINAL' : null;
    const pending = state.requests.filter((r) => canDecide(actor, r)).length;
    return HttpResponse.json({ pending, approverStep });
  }),

  http.get('*/api/leave/calendar', async ({ request }) => {
    await delay(120);
    const url = new URL(request.url);
    const from = url.searchParams.get('from') ?? todayISO();
    const to = url.searchParams.get('to') ?? todayISO();
    const actor = mockStore.getCurrentMockUser();
    const ids = new Set<string>([actor.id]);
    if (actor.role === 'SUPER_ADMIN') mockStore.users.forEach((u) => ids.add(u.id));
    else if (actor.role === 'ADMIN') mockStore.users.filter((u) => u.managerId === actor.id).forEach((u) => ids.add(u.id));
    else if (actor.managerId) {
      ids.add(actor.managerId);
      mockStore.users.filter((u) => u.managerId === actor.managerId).forEach((u) => ids.add(u.id));
    }
    const entries: LeaveCalendarEntry[] = state.requests
      .filter((r) => ids.has(r.userId) && HOLDS_DAYS.includes(r.status) && r.startDate <= to && r.endDate >= from)
      .map((r) => ({
        requestId: r.id,
        userId: r.userId,
        userName: mockStore.users.find((u) => u.id === r.userId)?.name ?? 'Unknown',
        leaveType: r.leaveType,
        startDate: r.startDate,
        endDate: r.endDate,
        partOfDay: r.partOfDay,
        status: r.status,
      }));
    return HttpResponse.json(entries);
  }),

  http.get('*/api/leave/report', async ({ request }) => {
    await delay(150);
    const denied = requireSuperAdmin('Only Super Admins can see the leave report.');
    if (denied) return denied;
    const y = Number(new URL(request.url).searchParams.get('year')) || year;
    const rows: LeaveReportRow[] = mockStore.users
      .filter((u) => u.status === 'ACTIVE')
      .sort((a, b) => a.name.localeCompare(b.name))
      .map((u) => {
        const b = balanceOf(u, y);
        const [p, a, s] = b.balances;
        return {
          userId: u.id,
          name: u.name,
          employmentType: b.employmentType,
          startDate: b.startDate,
          personalEntitlement: p.entitlement ?? 0,
          personalTaken: p.taken,
          personalPending: p.pending,
          personalRemaining: p.remaining ?? 0,
          annualEligibleFrom: b.annualEligibleFrom,
          annualEntitlement: a.entitlement ?? 0,
          annualTaken: a.taken,
          annualPending: a.pending,
          annualRemaining: a.remaining ?? 0,
          sickTaken: s.taken,
        };
      });
    return HttpResponse.json(rows);
  }),

  http.get('*/api/leave/report/export', async ({ request }) => {
    const denied = requireSuperAdmin('Only Super Admins can see the leave report.');
    if (denied) return denied;
    const url = new URL(request.url);
    const y = url.searchParams.get('year') ?? String(year);
    const format = url.searchParams.get('format') === 'csv' ? 'csv' : 'xlsx';
    const csv = '﻿Name,Personal taken,Annual taken,Sick days\r\n' +
      mockStore.users.map((u) => {
        const [p, a, s] = balanceOf(u, Number(y)).balances;
        return `"${u.name.replace(/"/g, '""')}",${p.taken},${a.taken},${s.taken}`;
      }).join('\r\n');
    // Mock mode only: the "xlsx" is CSV text, enough to check the download works.
    return new HttpResponse(csv, {
      headers: {
        'Content-Type': format === 'csv' ? 'text/csv; charset=utf-8' : 'application/octet-stream',
        'Content-Disposition': `attachment; filename="leave-report-${y}.${format}"`,
      },
    });
  }),

  http.get('*/api/leave/settings', () => HttpResponse.json(settingsResponse())),

  http.put('*/api/leave/settings', async ({ request }) => {
    await delay(150);
    const denied = requireSuperAdmin('Only Super Admins can change leave settings.');
    if (denied) return denied;
    const body = (await request.json()) as LeaveSettings;
    const errors: Array<{ field: string; message: string }> = (Object.keys(DEFAULT_SETTINGS) as Array<keyof NumericSettings>)
      .filter((k) => !Number.isInteger(body[k]) || body[k] < 0 || body[k] > 366)
      .map((k) => ({ field: k, message: 'Enter a whole number from 0 to 366.' }));
    const first = body.firstApproverId || DEFAULT_APPROVERS.first;
    const final = body.finalApproverId || DEFAULT_APPROVERS.final;
    if (first === final) errors.push({ field: 'finalApproverId', message: 'The first and final approver must be different people.' });
    if (errors.length) return err(400, errors[0].message, errors);
    state.settings = {
      personalDays: body.personalDays,
      annualDays: body.annualDays,
      annualWaitMonthsAfterProbation: body.annualWaitMonthsAfterProbation,
      noticeWorkingDays: body.noticeWorkingDays,
      sickBackdateDays: body.sickBackdateDays,
    };
    state.approvers = { first, final };
    return HttpResponse.json(settingsResponse());
  }),

  http.get('*/api/leave/holidays', ({ request }) => {
    const y = new URL(request.url).searchParams.get('year') ?? String(year);
    return HttpResponse.json(state.holidays.filter((h) => h.date.startsWith(y)).sort((a, b) => a.date.localeCompare(b.date)));
  }),

  http.post('*/api/leave/holidays', async ({ request }) => {
    await delay(120);
    const denied = requireSuperAdmin('Only Super Admins can change public holidays.');
    if (denied) return denied;
    const body = (await request.json()) as Omit<PublicHoliday, 'id'>;
    if (state.holidays.some((h) => h.date === body.date)) {
      const message = `${fmt(body.date)} is already a public holiday.`;
      return err(400, message, [{ field: 'date', message }]);
    }
    const holiday = { id: `hol-${Date.now()}`, date: body.date, name: body.name.trim() };
    state.holidays.push(holiday);
    return HttpResponse.json(holiday, { status: 201 });
  }),

  http.put('*/api/leave/holidays/:id', async ({ params, request }) => {
    await delay(120);
    const denied = requireSuperAdmin('Only Super Admins can change public holidays.');
    if (denied) return denied;
    const holiday = state.holidays.find((h) => h.id === params.id);
    if (!holiday) return err(404, 'Public holiday not found.');
    const body = (await request.json()) as Omit<PublicHoliday, 'id'>;
    if (state.holidays.some((h) => h.id !== holiday.id && h.date === body.date)) {
      const message = `${fmt(body.date)} is already a public holiday.`;
      return err(400, message, [{ field: 'date', message }]);
    }
    Object.assign(holiday, { date: body.date, name: body.name.trim() });
    return HttpResponse.json(holiday);
  }),

  http.delete('*/api/leave/holidays/:id', async ({ params }) => {
    const denied = requireSuperAdmin('Only Super Admins can change public holidays.');
    if (denied) return denied;
    state.holidays = state.holidays.filter((h) => h.id !== params.id);
    return new HttpResponse(null, { status: 204 });
  }),
];

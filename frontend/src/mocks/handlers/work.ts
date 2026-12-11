import { http, HttpResponse } from 'msw';
import { mockStore } from '../store';
import { addDaysISO, todayISO } from '../../utils/dates';
import type {
  CallMember,
  CallPerson,
  DailyUpdate,
  PersonRef,
  ProjectRef,
  UpdateLine,
  UpdateLineResult,
  WorkProject,
  WorkProjectStatus,
  WorkTask,
  WorkTaskStatus,
} from '../../types/work';

// Mock of /api/work (SPEC.md, section 12), kept in memory, with invented sample work. Leave and public holidays
// are not modelled here: only weekends are non-working days.

interface StoredProject {
  id: string;
  name: string;
  code: string;
  clientName: string | null;
  status: WorkProjectStatus;
  leadId: string | null;
  description: string | null;
}
interface StoredLine {
  id: string;
  text: string;
  projectId: string | null;
  taskId: string | null;
}
interface StoredUpdate {
  id: string;
  userId: string;
  date: string;
  done: StoredLine[];
  next: StoredLine[];
  blockers: string | null;
  edited: boolean;
  imported: boolean;
  updatedAt: string;
}
interface StoredTask {
  id: string;
  title: string;
  notes: string | null;
  projectId: string | null;
  assigneeId: string;
  reviewerId: string | null;
  createdById: string;
  dueDate: string | null;
  status: WorkTaskStatus;
  urgent: boolean;
  doneAt: string | null;
  createdAt: string;
  updatedAt: string;
}

let seq = 0;
const newId = (prefix: string) => `${prefix}-${Date.now().toString(36)}-${++seq}`;
const isWeekday = (iso: string) => {
  const d = new Date(`${iso}T00:00:00`).getDay();
  return d !== 0 && d !== 6;
};
const workingDay = (from: string, step: number) => {
  let d = addDaysISO(from, step);
  while (!isWeekday(d)) d = addDaysISO(d, step);
  return d;
};

const seed = () => {
  const today = todayISO();
  const prev = workingDay(today, -1);
  const prev2 = workingDay(prev, -1);
  const projects: StoredProject[] = [
    { id: 'wp-ex', name: 'Example Co market entry', code: 'EX', clientName: 'Example Co', status: 'ACTIVE', leadId: 'usr-ploy', description: 'Market entry study for a consumer brand.' },
    { id: 'wp-bd', name: 'Business development', code: 'BD', clientName: null, status: 'ACTIVE', leadId: 'usr-super', description: null },
    { id: 'wp-dd', name: 'Sample Corp due diligence', code: 'DD', clientName: 'Sample Corp', status: 'ON_HOLD', leadId: 'usr-2', description: null },
    { id: 'wp-old', name: 'Old pilot project', code: 'OLD', clientName: null, status: 'CLOSED', leadId: null, description: null },
  ];
  const line = (text: string, projectId: string | null = null, taskId: string | null = null): StoredLine => ({ id: newId('wl'), text, projectId, taskId });
  const at = (d: string) => `${d}T10:00:00Z`;
  const tasks: StoredTask[] = [
    { id: 'wt-1', title: 'Draft the store operations slides', notes: null, projectId: 'wp-ex', assigneeId: 'usr-1', reviewerId: 'usr-ploy', createdById: 'usr-ploy', dueDate: today, status: 'IN_PROGRESS', urgent: true, doneAt: null, createdAt: at(prev2), updatedAt: at(prev) },
    { id: 'wt-2', title: 'Update the BD pipeline list', notes: 'Add the new leads from the trade fair.', projectId: 'wp-bd', assigneeId: 'usr-1', reviewerId: null, createdById: 'usr-super', dueDate: prev2, status: 'TODO', urgent: false, doneAt: null, createdAt: at(prev2), updatedAt: at(prev2) },
    { id: 'wt-3', title: 'Supplier shortlist', notes: null, projectId: 'wp-ex', assigneeId: 'usr-2', reviewerId: null, createdById: 'usr-ploy', dueDate: addDaysISO(today, 3), status: 'TODO', urgent: false, doneAt: null, createdAt: at(prev), updatedAt: at(prev) },
    { id: 'wt-4', title: 'Label review with the client', notes: null, projectId: 'wp-ex', assigneeId: 'usr-ploy', reviewerId: null, createdById: 'usr-ploy', dueDate: null, status: 'BLOCKED', urgent: false, doneAt: null, createdAt: at(prev2), updatedAt: at(prev) },
    { id: 'wt-5', title: 'Kick-off notes', notes: null, projectId: 'wp-dd', assigneeId: 'usr-2', reviewerId: null, createdById: 'usr-2', dueDate: prev2, status: 'DONE', urgent: false, doneAt: at(prev2), createdAt: at(prev2), updatedAt: at(prev2) },
  ];
  const update = (userId: string, date: string, done: StoredLine[], next: StoredLine[], blockers: string | null = null): StoredUpdate => ({
    id: newId('wu'), userId, date, done, next, blockers, edited: false, imported: false, updatedAt: at(date),
  });
  const updates: StoredUpdate[] = [
    update('usr-1', prev2, [line('Kick-off call notes', 'wp-ex')], [line('Store operations slides', 'wp-ex', 'wt-1')]),
    update('usr-1', prev, [line('First half of the slides', 'wp-ex')], [line('Draft the store operations slides', 'wp-ex', 'wt-1'), line('Update the BD pipeline list', 'wp-bd', 'wt-2'), line('Read the market report')]),
    update('usr-2', prev, [line('Kick-off notes', 'wp-dd', 'wt-5')], [line('Supplier shortlist', 'wp-ex', 'wt-3')], 'Waiting for the client data room'),
    update('usr-ploy', prev, [line('Client call', 'wp-ex')], [line('Label review with the client', 'wp-ex', 'wt-4')]),
    update('usr-ploy', today, [line('Prepared the call agenda', 'wp-ex')], [line('Label review with the client', 'wp-ex', 'wt-4')]),
  ];
  return { projects, tasks, updates, callOrder: null as { userId: string; included: boolean }[] | null };
};

let state = seed();

// Tests call this so each test starts from the sample work.
export const resetWorkStore = () => {
  state = seed();
};

const me = () => mockStore.getCurrentMockUser();
const isAdmin = () => me().role === 'ADMIN' || me().role === 'SUPER_ADMIN';
const isSuper = () => me().role === 'SUPER_ADMIN';
const activeUsers = () => mockStore.users.filter((u) => u.status === 'ACTIVE');
const person = (id: string | null): PersonRef | null => {
  if (!id) return null;
  const u = mockStore.users.find((x) => x.id === id);
  return { id, name: u?.name ?? 'Unknown' };
};
const projectRef = (id: string | null): ProjectRef | null => {
  const p = state.projects.find((x) => x.id === id);
  return p ? { id: p.id, name: p.name, code: p.code, status: p.status } : null;
};
const err = (status: number, message: string, field?: string) =>
  HttpResponse.json({ status, message, ...(field ? { errors: [{ field, message }] } : {}) }, { status });
const forbidden = () => err(403, "You don't have permission to do this.");

const toLine = (l: StoredLine): UpdateLine => {
  const t = state.tasks.find((x) => x.id === l.taskId);
  return { id: l.id, text: l.text, project: projectRef(l.projectId), taskId: t ? t.id : null, taskTitle: t?.title ?? null, taskStatus: t?.status ?? null };
};
const toUpdate = (u: StoredUpdate | undefined): DailyUpdate | null =>
  u ? { id: u.id, date: u.date, done: u.done.map(toLine), next: u.next.map(toLine), blockers: u.blockers, edited: u.edited, imported: u.imported, updatedAt: u.updatedAt } : null;

const canEditTask = (t: StoredTask) => isAdmin() || [t.createdById, t.assigneeId, t.reviewerId].includes(me().id);
const toTask = (t: StoredTask): WorkTask => ({
  id: t.id, title: t.title, notes: t.notes, project: projectRef(t.projectId), assignee: person(t.assigneeId)!, reviewer: person(t.reviewerId),
  createdBy: person(t.createdById)!, dueDate: t.dueDate, status: t.status, urgent: t.urgent, doneAt: t.doneAt, createdAt: t.createdAt,
  updatedAt: t.updatedAt, overdue: !!t.dueDate && t.dueDate < todayISO() && t.status !== 'DONE',
  canEdit: canEditTask(t), canDelete: isAdmin() || t.createdById === me().id,
});

const lineResults = (filter: (u: StoredUpdate, l: StoredLine) => boolean): UpdateLineResult[] =>
  state.updates
    .flatMap((u) => [
      ...u.done.map((l) => ({ u, l, kind: 'DONE' as const })),
      ...u.next.map((l) => ({ u, l, kind: 'NEXT' as const })),
    ])
    .filter(({ u, l }) => filter(u, l))
    .sort((a, b) => b.u.date.localeCompare(a.u.date))
    .map(({ u, l, kind }) => {
      const line = toLine(l);
      return { id: l.id, date: u.date, person: person(u.userId)!, kind, text: l.text, project: line.project, taskId: line.taskId, taskTitle: line.taskTitle };
    });

const page = <T,>(items: T[], url: URL, fallback = 30) => {
  const p = Number(url.searchParams.get('page') ?? 0);
  const size = Number(url.searchParams.get('size') ?? fallback);
  return { content: items.slice(p * size, p * size + size), number: p, size, totalElements: items.length, totalPages: Math.max(1, Math.ceil(items.length / size)) };
};

const members = (): CallMember[] => {
  const users = activeUsers();
  const saved = (state.callOrder ?? []).filter((m) => users.some((u) => u.id === m.userId));
  const rest = users.filter((u) => !saved.some((m) => m.userId === u.id)).sort((a, b) => a.name.localeCompare(b.name));
  return [
    ...saved.map((m) => ({ userId: m.userId, included: m.included })),
    ...rest.map((u) => ({ userId: u.id, included: true })),
  ].map((m) => {
    const u = users.find((x) => x.id === m.userId)!;
    return { userId: u.id, name: u.name, included: m.included, crmAccess: (u as { crmAccess?: boolean }).crmAccess !== false };
  });
};

const projectResponse = (p: StoredProject): WorkProject => {
  const tasks = state.tasks.filter((t) => t.projectId === p.id);
  const counts = { TODO: 0, IN_PROGRESS: 0, IN_REVIEW: 0, DONE: 0, BLOCKED: 0 } as Record<WorkTaskStatus, number>;
  tasks.forEach((t) => counts[t.status]++);
  const lines = lineResults((_, l) => l.projectId === p.id);
  return {
    id: p.id, name: p.name, code: p.code, clientName: p.clientName, accountId: null, accountName: null, status: p.status,
    lead: person(p.leadId), description: p.description, taskCounts: counts,
    openTasks: tasks.filter((t) => t.status !== 'DONE').length,
    overdueTasks: tasks.filter((t) => t.status !== 'DONE' && t.dueDate && t.dueDate < todayISO()).length,
    lastActivity: lines[0]?.date ?? null, canEdit: isAdmin(),
  };
};

type LineBody = { text: string; projectId?: string | null; taskId?: string | null };
const recognise = (l: LineBody): StoredLine => {
  let { text } = l;
  let projectId = l.projectId ?? null;
  const task = state.tasks.find((t) => t.id === l.taskId);
  if (task?.projectId) projectId = task.projectId;
  if (!projectId) {
    const m = /^\s*[-•*]?\s*([^:]{1,60}):\s*(.+)$/.exec(text);
    const p = m && state.projects.find((x) => x.status !== 'CLOSED' && [x.code.toLowerCase(), x.name.toLowerCase()].includes(m[1].trim().toLowerCase()));
    if (p && m) {
      projectId = p.id;
      text = m[2].trim();
    }
  }
  return { id: newId('wl'), text: text.trim(), projectId, taskId: task?.id ?? null };
};

const myDay = (date: string) => {
  const mine = state.updates.filter((u) => u.userId === me().id);
  const previous = mine.filter((u) => u.date < date).sort((a, b) => b.date.localeCompare(a.date))[0];
  return {
    date, workingDay: isWeekday(date), holidayName: null, leave: null,
    update: toUpdate(mine.find((u) => u.date === date)), previous: toUpdate(previous),
  };
};

export const workHandlers = [
  http.get('*/api/work/updates/me', ({ request }) => {
    const date = new URL(request.url).searchParams.get('date') || todayISO();
    return HttpResponse.json(myDay(date));
  }),
  http.put('*/api/work/updates/me', async ({ request }) => {
    const date = new URL(request.url).searchParams.get('date')!;
    if (date > addDaysISO(todayISO(), 14)) return err(400, 'You can plan up to 14 days ahead.', 'date');
    const body = (await request.json()) as { done: LineBody[]; next: LineBody[]; blockers: string | null };
    const existing = state.updates.find((u) => u.userId === me().id && u.date === date);
    const done = body.done.filter((l) => l.text?.trim()).map(recognise);
    const next = body.next.filter((l) => l.text?.trim()).map(recognise);
    const blockers = body.blockers?.trim() || null;
    state.updates = state.updates.filter((u) => u !== existing);
    if (done.length || next.length || blockers) {
      // W6: a task line newly in Done moves the task on.
      done.forEach((l) => {
        const t = state.tasks.find((x) => x.id === l.taskId);
        const wasDone = existing?.done.some((x) => x.taskId === l.taskId);
        if (t && !wasDone && canEditTask(t) && t.status !== 'DONE' && t.status !== 'IN_REVIEW') {
          t.status = t.reviewerId && t.reviewerId !== me().id ? 'IN_REVIEW' : 'DONE';
          if (t.status === 'DONE') t.doneAt = new Date().toISOString();
          t.updatedAt = new Date().toISOString();
        }
      });
      state.updates.push({
        id: existing?.id ?? newId('wu'), userId: me().id, date, done, next, blockers,
        edited: !!existing && todayISO() > date, imported: existing?.imported ?? false, updatedAt: new Date().toISOString(),
      });
    }
    return HttpResponse.json(myDay(date));
  }),
  http.get('*/api/work/updates/day', ({ request }) => {
    const date = new URL(request.url).searchParams.get('date') || todayISO();
    const people: CallPerson[] = members()
      .filter((m) => m.included)
      .map((m) => {
        const u = toUpdate(state.updates.find((x) => x.userId === m.userId && x.date === date));
        return { person: { id: m.userId, name: m.name }, status: u ? 'UPDATED' : 'NOT_UPDATED', leave: null, update: u };
      });
    return HttpResponse.json({
      date, workingDay: isWeekday(date), holidayName: null, people,
      previousWorkingDay: workingDay(date, -1), nextWorkingDay: workingDay(date, 1),
    });
  }),
  http.get('*/api/work/updates/grid', ({ request }) => {
    const url = new URL(request.url);
    const from = url.searchParams.get('from')!;
    const to = url.searchParams.get('to')!;
    const days: { date: string; holidayName: null }[] = [];
    for (let d = from; d <= to && days.length < 62; d = addDaysISO(d, 1)) if (isWeekday(d)) days.push({ date: d, holidayName: null });
    const rows = members()
      .filter((m) => m.included)
      .map((m) => ({
        person: { id: m.userId, name: m.name },
        cells: days.flatMap(({ date }) => {
          const u = state.updates.find((x) => x.userId === m.userId && x.date === date);
          return u ? [{ date, done: u.done.map(toLine), next: u.next.map(toLine), blockers: u.blockers, leave: null }] : [];
        }),
      }));
    return HttpResponse.json({ from, to, days, rows });
  }),
  http.get('*/api/work/updates/grid/export', () =>
    new HttpResponse(new Blob(['mock export'], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }))
  ),
  http.get('*/api/work/updates/search', ({ request }) => {
    const url = new URL(request.url);
    const q = url.searchParams.get('q')?.toLowerCase();
    const userId = url.searchParams.get('userId');
    const projectId = url.searchParams.get('projectId');
    const from = url.searchParams.get('from');
    const to = url.searchParams.get('to');
    const results = lineResults(
      (u, l) =>
        (!q || l.text.toLowerCase().includes(q) || (person(u.userId)?.name.toLowerCase().includes(q) ?? false)) &&
        (!userId || u.userId === userId) &&
        (!projectId || l.projectId === projectId) &&
        (!from || u.date >= from) &&
        (!to || u.date <= to)
    );
    return HttpResponse.json(page(results, url));
  }),

  http.get('*/api/work/people', () =>
    HttpResponse.json(activeUsers().map((u) => ({ id: u.id, name: u.name })).sort((a, b) => a.name.localeCompare(b.name)))
  ),

  http.get('*/api/work/tasks/count', () => {
    const mine = state.tasks.filter((t) => t.assigneeId === me().id && t.status !== 'DONE');
    return HttpResponse.json({
      overdue: mine.filter((t) => t.dueDate && t.dueDate < todayISO()).length,
      dueToday: mine.filter((t) => t.dueDate === todayISO()).length,
      open: mine.length,
    });
  }),
  http.get('*/api/work/tasks/:id', ({ params }) => {
    const t = state.tasks.find((x) => x.id === params.id);
    if (!t) return err(404, 'Task not found.');
    return HttpResponse.json({ task: toTask(t), mentions: lineResults((_, l) => l.taskId === t.id) });
  }),
  http.get('*/api/work/tasks', ({ request }) => {
    const url = new URL(request.url);
    const s = url.searchParams;
    const q = s.get('q')?.toLowerCase();
    const statuses = s.get('status')?.split(',');
    const today = todayISO();
    const due = s.get('due');
    const list = state.tasks
      .filter(
        (t) =>
          (!q || t.title.toLowerCase().includes(q) || (t.notes ?? '').toLowerCase().includes(q)) &&
          (s.get('mine') !== 'true' || t.assigneeId === me().id) &&
          (!s.get('assigneeId') || t.assigneeId === s.get('assigneeId')) &&
          (!s.get('projectId') || t.projectId === s.get('projectId')) &&
          (!statuses || statuses.includes(t.status)) &&
          (s.get('urgent') !== 'true' || t.urgent) &&
          (!due ||
            (due === 'overdue' && !!t.dueDate && t.dueDate < today && t.status !== 'DONE') ||
            (due === 'today' && t.dueDate === today) ||
            (due === 'week' && !!t.dueDate && t.dueDate >= today && t.dueDate <= addDaysISO(today, 7)) ||
            (due === 'none' && !t.dueDate))
      )
      .sort((a, b) => (a.dueDate ?? '9999').localeCompare(b.dueDate ?? '9999') || Number(b.urgent) - Number(a.urgent))
      .map(toTask);
    return HttpResponse.json(page(list, url, 50));
  }),
  http.post('*/api/work/tasks', async ({ request }) => {
    const b = (await request.json()) as Partial<StoredTask>;
    if (!b.title?.trim()) return err(400, 'Enter a title.', 'title');
    if (!b.assigneeId) return err(400, 'Choose who does it.', 'assigneeId');
    const now = new Date().toISOString();
    const t: StoredTask = {
      id: newId('wt'), title: b.title.trim(), notes: b.notes || null, projectId: b.projectId ?? null, assigneeId: b.assigneeId,
      reviewerId: b.reviewerId ?? null, createdById: me().id, dueDate: b.dueDate ?? null, status: b.status ?? 'TODO',
      urgent: !!b.urgent, doneAt: b.status === 'DONE' ? now : null, createdAt: now, updatedAt: now,
    };
    state.tasks.push(t);
    return HttpResponse.json(toTask(t), { status: 201 });
  }),
  http.put('*/api/work/tasks/:id', async ({ params, request }) => {
    const t = state.tasks.find((x) => x.id === params.id);
    if (!t) return err(404, 'Task not found.');
    if (!canEditTask(t)) return forbidden();
    const b = (await request.json()) as Partial<StoredTask>;
    Object.assign(t, {
      title: b.title?.trim() || t.title, notes: b.notes || null, projectId: b.projectId ?? null, assigneeId: b.assigneeId ?? t.assigneeId,
      reviewerId: b.reviewerId ?? null, dueDate: b.dueDate ?? null, status: b.status ?? t.status, urgent: !!b.urgent,
      updatedAt: new Date().toISOString(),
    });
    t.doneAt = t.status === 'DONE' ? t.doneAt ?? new Date().toISOString() : null;
    return HttpResponse.json(toTask(t));
  }),
  http.patch('*/api/work/tasks/:id/status', async ({ params, request }) => {
    const t = state.tasks.find((x) => x.id === params.id);
    if (!t) return err(404, 'Task not found.');
    if (!canEditTask(t)) return forbidden();
    const { status } = (await request.json()) as { status: WorkTaskStatus };
    t.status = status;
    t.doneAt = status === 'DONE' ? new Date().toISOString() : null;
    t.updatedAt = new Date().toISOString();
    return HttpResponse.json(toTask(t));
  }),
  http.delete('*/api/work/tasks/:id', ({ params }) => {
    const t = state.tasks.find((x) => x.id === params.id);
    if (!t) return err(404, 'Task not found.');
    if (!(isAdmin() || t.createdById === me().id)) return forbidden();
    state.tasks = state.tasks.filter((x) => x !== t);
    state.updates.forEach((u) => [...u.done, ...u.next].forEach((l) => l.taskId === t.id && (l.taskId = null)));
    return new HttpResponse(null, { status: 204 });
  }),

  http.get('*/api/work/projects/:id/timeline', ({ params, request }) =>
    HttpResponse.json(page(lineResults((_, l) => l.projectId === params.id), new URL(request.url)))
  ),
  http.get('*/api/work/projects/:id', ({ params }) => {
    const p = state.projects.find((x) => x.id === params.id);
    return p ? HttpResponse.json(projectResponse(p)) : err(404, 'Project not found.');
  }),
  http.get('*/api/work/projects', () => {
    const order: WorkProjectStatus[] = ['ACTIVE', 'ON_HOLD', 'CLOSED'];
    return HttpResponse.json(
      [...state.projects].sort((a, b) => order.indexOf(a.status) - order.indexOf(b.status) || a.name.localeCompare(b.name)).map(projectResponse)
    );
  }),
  ...(['post', 'put'] as const).map((method) =>
    http[method](method === 'post' ? '*/api/work/projects' : '*/api/work/projects/:id', async ({ params, request }) => {
      if (!isAdmin()) return err(403, 'Only Admins and Super Admins can create or change projects.');
      const b = (await request.json()) as Partial<StoredProject>;
      const code = (b.code ?? '').trim().toUpperCase();
      const clash = state.projects.find((p) => p.code === code && p.id !== params.id);
      if (clash) return err(400, 'Another project already uses this code.', 'code');
      const existing = state.projects.find((p) => p.id === params.id);
      const p: StoredProject = {
        id: existing?.id ?? newId('wp'), name: (b.name ?? '').trim(), code, clientName: b.clientName || null,
        status: b.status ?? 'ACTIVE', leadId: b.leadId ?? null, description: b.description || null,
      };
      state.projects = [...state.projects.filter((x) => x !== existing), p];
      return HttpResponse.json(projectResponse(p), { status: existing ? 200 : 201 });
    })
  ),

  http.get('*/api/work/call-members', () => (isSuper() ? HttpResponse.json(members()) : forbidden())),
  http.put('*/api/work/call-members', async ({ request }) => {
    if (!isSuper()) return forbidden();
    state.callOrder = (await request.json()) as { userId: string; included: boolean }[];
    return HttpResponse.json(members());
  }),

  http.post('*/api/work/import/preview', () =>
    isSuper() ? err(400, 'The tracker import needs the real backend; it is not available in mock mode.') : forbidden()
  ),
  http.post('*/api/work/import', () => (isSuper() ? err(400, 'The tracker import needs the real backend.') : forbidden())),
];

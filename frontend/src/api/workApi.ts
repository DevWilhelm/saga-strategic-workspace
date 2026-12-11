import { apiClient, EXPORT_TIMEOUT_MS } from './client';
import type { PageResponse } from '../types/common';
import type {
  CallMember,
  DailyCall,
  DailyUpdateInput,
  Grid,
  ImportPreview,
  ImportResult,
  MyDay,
  PersonRef,
  TaskCount,
  TaskSearch,
  UpdateLineResult,
  WorkProject,
  WorkProjectInput,
  WorkTask,
  WorkTaskDetail,
  WorkTaskInput,
  WorkTaskStatus,
} from '../types/work';

const clean = (lines: DailyUpdateInput['done']) =>
  lines.filter((l) => l.text.trim()).map((l) => ({ text: l.text.trim(), projectId: l.projectId, taskId: l.taskId }));

// Work Plan (SPEC.md, section 12), all under /api/work.
export const workApi = {
  myDay: async (date?: string): Promise<MyDay> =>
    (await apiClient.get<MyDay>('/work/updates/me', { params: date ? { date } : {} })).data,

  saveMyDay: async (date: string, input: DailyUpdateInput): Promise<MyDay> =>
    (
      await apiClient.put<MyDay>('/work/updates/me', { done: clean(input.done), next: clean(input.next), blockers: input.blockers }, {
        params: { date },
      })
    ).data,

  day: async (date?: string): Promise<DailyCall> =>
    (await apiClient.get<DailyCall>('/work/updates/day', { params: date ? { date } : {} })).data,

  grid: async (from: string, to: string): Promise<Grid> =>
    (await apiClient.get<Grid>('/work/updates/grid', { params: { from, to } })).data,

  exportGrid: async (from: string, to: string): Promise<Blob> =>
    (
      await apiClient.get<Blob>('/work/updates/grid/export', {
        params: { from, to },
        responseType: 'blob',
        timeout: EXPORT_TIMEOUT_MS,
      })
    ).data,

  searchLines: async (params: {
    q?: string;
    userId?: string;
    projectId?: string;
    from?: string;
    to?: string;
    page: number;
    size: number;
  }): Promise<PageResponse<UpdateLineResult>> => {
    const p: Record<string, string> = { page: String(params.page), size: String(params.size) };
    if (params.q?.trim()) p.q = params.q.trim();
    if (params.userId) p.userId = params.userId;
    if (params.projectId) p.projectId = params.projectId;
    if (params.from) p.from = params.from;
    if (params.to) p.to = params.to;
    return (await apiClient.get<PageResponse<UpdateLineResult>>('/work/updates/search', { params: p })).data;
  },

  tasks: async (s: TaskSearch): Promise<PageResponse<WorkTask>> => {
    const p: Record<string, string> = { page: String(s.page), size: String(s.size) };
    if (s.q?.trim()) p.q = s.q.trim();
    if (s.mine) p.mine = 'true';
    if (s.assigneeId) p.assigneeId = s.assigneeId;
    if (s.reviewerId) p.reviewerId = s.reviewerId;
    if (s.projectId) p.projectId = s.projectId;
    if (s.status?.length) p.status = s.status.join(',');
    if (s.due) p.due = s.due;
    if (s.urgent) p.urgent = 'true';
    return (await apiClient.get<PageResponse<WorkTask>>('/work/tasks', { params: p })).data;
  },
  task: async (id: string): Promise<WorkTaskDetail> => (await apiClient.get<WorkTaskDetail>(`/work/tasks/${id}`)).data,
  taskCount: async (): Promise<TaskCount> => (await apiClient.get<TaskCount>('/work/tasks/count')).data,
  createTask: async (t: WorkTaskInput): Promise<WorkTask> => (await apiClient.post<WorkTask>('/work/tasks', t)).data,
  updateTask: async (id: string, t: WorkTaskInput): Promise<WorkTask> =>
    (await apiClient.put<WorkTask>(`/work/tasks/${id}`, t)).data,
  setTaskStatus: async (id: string, status: WorkTaskStatus): Promise<WorkTask> =>
    (await apiClient.patch<WorkTask>(`/work/tasks/${id}/status`, { status })).data,
  deleteTask: async (id: string): Promise<void> => {
    await apiClient.delete(`/work/tasks/${id}`);
  },

  projects: async (): Promise<WorkProject[]> => (await apiClient.get<WorkProject[]>('/work/projects')).data,
  project: async (id: string): Promise<WorkProject> => (await apiClient.get<WorkProject>(`/work/projects/${id}`)).data,
  createProject: async (p: WorkProjectInput): Promise<WorkProject> =>
    (await apiClient.post<WorkProject>('/work/projects', p)).data,
  updateProject: async (id: string, p: WorkProjectInput): Promise<WorkProject> =>
    (await apiClient.put<WorkProject>(`/work/projects/${id}`, p)).data,
  timeline: async (id: string, page: number, size: number): Promise<PageResponse<UpdateLineResult>> =>
    (await apiClient.get<PageResponse<UpdateLineResult>>(`/work/projects/${id}/timeline`, { params: { page, size } })).data,

  people: async (): Promise<PersonRef[]> => (await apiClient.get<PersonRef[]>('/work/people')).data,

  callMembers: async (): Promise<CallMember[]> => (await apiClient.get<CallMember[]>('/work/call-members')).data,
  saveCallMembers: async (members: { userId: string; included: boolean }[]): Promise<CallMember[]> =>
    (await apiClient.put<CallMember[]>('/work/call-members', members)).data,

  importPreview: async (file: File): Promise<ImportPreview> => {
    const form = new FormData();
    form.append('file', file);
    return (
      await apiClient.post<ImportPreview>('/work/import/preview', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        timeout: EXPORT_TIMEOUT_MS,
      })
    ).data;
  },
  importRun: async (file: File, mapping: Record<string, string>): Promise<ImportResult> => {
    const form = new FormData();
    form.append('file', file);
    form.append('mapping', JSON.stringify(mapping));
    return (
      await apiClient.post<ImportResult>('/work/import', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        timeout: EXPORT_TIMEOUT_MS,
      })
    ).data;
  },
};

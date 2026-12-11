import { useCallback } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { workApi } from '../../../api/workApi';
import type { DailyUpdateInput, TaskSearch, WorkProjectInput, WorkTaskInput, WorkTaskStatus } from '../../../types/work';

export const workKeys = {
  all: ['work'] as const,
  myDay: (date?: string) => ['work', 'myDay', date ?? 'today'] as const,
  day: (date?: string) => ['work', 'day', date ?? 'today'] as const,
  grid: (from: string, to: string) => ['work', 'grid', from, to] as const,
  lines: (params: object) => ['work', 'lines', params] as const,
  tasks: (s: TaskSearch) => ['work', 'tasks', s] as const,
  task: (id: string) => ['work', 'task', id] as const,
  taskCount: ['work', 'taskCount'] as const,
  projects: ['work', 'projects'] as const,
  project: (id: string) => ['work', 'project', id] as const,
  timeline: (id: string, page: number) => ['work', 'timeline', id, page] as const,
  callMembers: ['work', 'callMembers'] as const,
  people: ['work', 'people'] as const,
};

const useInvalidateWork = () => {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: workKeys.all });
};

export const useMyDay = (date?: string) =>
  useQuery({ queryKey: workKeys.myDay(date), queryFn: () => workApi.myDay(date), staleTime: 0 });

// After saving My Day: the editor already shows what was saved, so only views of other screens are marked out of date
// (they reload when next opened). Tasks reload only when a task line was in Done, since that can move the task on (W6).
const useAfterMyDaySave = () => {
  const queryClient = useQueryClient();
  return useCallback(
    (input: DailyUpdateInput) => {
      for (const key of ['myDay', 'day', 'grid', 'lines', 'timeline']) {
        queryClient.invalidateQueries({ queryKey: ['work', key], refetchType: 'none' });
      }
      if (input.done.some((l) => l.taskId)) {
        for (const key of ['tasks', 'task', 'taskCount', 'projects', 'project']) {
          queryClient.invalidateQueries({ queryKey: ['work', key] });
        }
      }
    },
    [queryClient]
  );
};

export const useSaveMyDay = () => {
  const after = useAfterMyDaySave();
  return useMutation({
    mutationFn: ({ date, input }: { date: string; input: DailyUpdateInput }) => workApi.saveMyDay(date, input),
    onSuccess: (_data, { input }) => after(input),
  });
};

/** Saves edits left when My Day closes; a failure here can't be shown, so it is ignored. */
export const useFlushMyDay = () => {
  const after = useAfterMyDaySave();
  return useCallback(
    (date: string, input: DailyUpdateInput) => {
      workApi.saveMyDay(date, input).then(() => after(input), () => undefined);
    },
    [after]
  );
};

export const useDailyCall = (date?: string) =>
  useQuery({ queryKey: workKeys.day(date), queryFn: () => workApi.day(date), staleTime: 0, placeholderData: keepPreviousData });

export const useGrid = (from: string, to: string, enabled = true) =>
  useQuery({ queryKey: workKeys.grid(from, to), queryFn: () => workApi.grid(from, to), enabled, placeholderData: keepPreviousData });

export const useLineSearch = (params: Parameters<typeof workApi.searchLines>[0], enabled = true) =>
  useQuery({
    queryKey: workKeys.lines(params),
    queryFn: () => workApi.searchLines(params),
    enabled,
    placeholderData: keepPreviousData,
  });

export const useTasks = (s: TaskSearch, enabled = true) =>
  useQuery({ queryKey: workKeys.tasks(s), queryFn: () => workApi.tasks(s), enabled, placeholderData: keepPreviousData, staleTime: 0 });

export const useTask = (id: string | null) =>
  useQuery({ queryKey: workKeys.task(id ?? ''), queryFn: () => workApi.task(id!), enabled: !!id });

export const useTaskCount = (enabled = true) =>
  useQuery({ queryKey: workKeys.taskCount, queryFn: workApi.taskCount, enabled, staleTime: 30_000, refetchInterval: 120_000 });

export const useSaveTask = () => {
  const invalidate = useInvalidateWork();
  return useMutation({
    mutationFn: ({ id, input }: { id?: string; input: WorkTaskInput }) =>
      id ? workApi.updateTask(id, input) : workApi.createTask(input),
    onSuccess: invalidate,
  });
};

export const useSetTaskStatus = () => {
  const invalidate = useInvalidateWork();
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: WorkTaskStatus }) => workApi.setTaskStatus(id, status),
    onSuccess: invalidate,
  });
};

export const useDeleteTask = () => {
  const invalidate = useInvalidateWork();
  return useMutation({ mutationFn: (id: string) => workApi.deleteTask(id), onSuccess: invalidate });
};

export const useWorkProjects = () => useQuery({ queryKey: workKeys.projects, queryFn: workApi.projects, staleTime: 30_000 });

export const useWorkProject = (id: string) =>
  useQuery({ queryKey: workKeys.project(id), queryFn: () => workApi.project(id), enabled: !!id });

export const useProjectTimeline = (id: string, page: number) =>
  useQuery({
    queryKey: workKeys.timeline(id, page),
    queryFn: () => workApi.timeline(id, page, 30),
    enabled: !!id,
    placeholderData: keepPreviousData,
  });

export const useSaveProject = () => {
  const invalidate = useInvalidateWork();
  return useMutation({
    mutationFn: ({ id, input }: { id?: string; input: WorkProjectInput }) =>
      id ? workApi.updateProject(id, input) : workApi.createProject(input),
    onSuccess: invalidate,
  });
};

export const useCallMembers = (enabled: boolean) =>
  useQuery({ queryKey: workKeys.callMembers, queryFn: workApi.callMembers, enabled });

export const useSaveCallMembers = () => {
  const invalidate = useInvalidateWork();
  return useMutation({ mutationFn: workApi.saveCallMembers, onSuccess: invalidate });
};

export const useWorkPeople = () => useQuery({ queryKey: workKeys.people, queryFn: workApi.people, staleTime: 5 * 60_000 });

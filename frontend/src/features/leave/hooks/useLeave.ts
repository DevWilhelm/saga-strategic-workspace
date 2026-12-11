import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { leaveApi } from '../../../api/leaveApi';
import type {
  ApplyLeaveDTO,
  ApproverStatus,
  LeaveBalance,
  LeaveCalendarEntry,
  LeaveReportRow,
  LeaveRequest,
  LeaveScope,
  LeaveSettings,
  LeaveStatus,
  PublicHoliday,
} from '../../../types/leave';

export const leaveKeys = {
  all: ['leave'] as const,
  balances: (year?: number, userId?: string) => ['leave', 'balances', year ?? 'current', userId ?? 'me'] as const,
  requests: (scope: LeaveScope, status?: LeaveStatus, year?: number) =>
    ['leave', 'requests', scope, status ?? 'any', year ?? 'current'] as const,
  approverStatus: ['leave', 'approver-status'] as const,
  calendar: (from: string, to: string) => ['leave', 'calendar', from, to] as const,
  report: (year: number) => ['leave', 'report', year] as const,
  settings: ['leave', 'settings'] as const,
  holidays: (year: number) => ['leave', 'holidays', year] as const,
};

export const useLeaveBalances = (year?: number, userId?: string, enabled = true) =>
  useQuery<LeaveBalance, Error>({
    queryKey: leaveKeys.balances(year, userId),
    queryFn: () => leaveApi.getBalances(year, userId),
    enabled,
    staleTime: 0,
  });

export const useLeaveRequests = (scope: LeaveScope, status?: LeaveStatus, year?: number) =>
  useQuery<LeaveRequest[], Error>({
    queryKey: leaveKeys.requests(scope, status, year),
    queryFn: () => leaveApi.getRequests(scope, { status, year }),
    staleTime: 0,
  });

// Whether I approve leave (and at which step), plus the menu badge. Refreshed every minute.
export const useLeaveApproverStatus = (enabled = true) =>
  useQuery<ApproverStatus, Error>({
    queryKey: leaveKeys.approverStatus,
    queryFn: leaveApi.getApproverStatus,
    enabled,
    refetchInterval: 60_000,
    staleTime: 30_000,
  });

export const useLeaveCalendar = (from: string, to: string) =>
  useQuery<LeaveCalendarEntry[], Error>({
    queryKey: leaveKeys.calendar(from, to),
    queryFn: () => leaveApi.getCalendar(from, to),
    staleTime: 0,
  });

export const useLeaveReport = (year: number) =>
  useQuery<LeaveReportRow[], Error>({
    queryKey: leaveKeys.report(year),
    queryFn: () => leaveApi.getReport(year),
    staleTime: 0,
  });

export const useLeaveSettings = () =>
  useQuery<LeaveSettings, Error>({
    queryKey: leaveKeys.settings,
    queryFn: leaveApi.getSettings,
    staleTime: 5 * 60_000,
  });

export const usePublicHolidays = (year: number) =>
  useQuery<PublicHoliday[], Error>({
    queryKey: leaveKeys.holidays(year),
    queryFn: () => leaveApi.getHolidays(year),
    staleTime: 5 * 60_000,
  });

// Any change to a request moves balances, lists, the calendar, the report and the badge.
const useInvalidateLeave = () => {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: leaveKeys.all });
};

export const useApplyLeave = () => {
  const invalidate = useInvalidateLeave();
  return useMutation<LeaveRequest, Error, ApplyLeaveDTO>({
    mutationFn: leaveApi.apply,
    onSuccess: invalidate,
  });
};

export const useDecideLeave = () => {
  const invalidate = useInvalidateLeave();
  return useMutation<LeaveRequest, Error, { id: string; decision: 'approve' | 'reject'; note?: string }>({
    mutationFn: ({ id, decision, note }) =>
      decision === 'approve' ? leaveApi.approve(id, note) : leaveApi.reject(id, note ?? ''),
    onSuccess: invalidate,
  });
};

export const useCancelLeave = () => {
  const invalidate = useInvalidateLeave();
  return useMutation<LeaveRequest, Error, string>({
    mutationFn: leaveApi.cancel,
    onSuccess: invalidate,
  });
};

export const useSaveLeaveSettings = () => {
  const invalidate = useInvalidateLeave();
  return useMutation<LeaveSettings, Error, LeaveSettings>({
    mutationFn: leaveApi.updateSettings,
    onSuccess: invalidate,
  });
};

export const useSaveHoliday = () => {
  const invalidate = useInvalidateLeave();
  return useMutation<PublicHoliday, Error, { id?: string; holiday: Omit<PublicHoliday, 'id'> }>({
    mutationFn: ({ id, holiday }) => (id ? leaveApi.updateHoliday(id, holiday) : leaveApi.createHoliday(holiday)),
    onSuccess: invalidate,
  });
};

export const useDeleteHoliday = () => {
  const invalidate = useInvalidateLeave();
  return useMutation<void, Error, string>({
    mutationFn: leaveApi.deleteHoliday,
    onSuccess: invalidate,
  });
};

import { apiClient, EXPORT_TIMEOUT_MS } from './client';
import type {
  ApplyLeaveDTO,
  ApproverStatus,
  LeaveBalance,
  LeaveCalendarEntry,
  LeavePreview,
  LeaveReportRow,
  LeaveRequest,
  LeaveScope,
  LeaveSettings,
  LeaveStatus,
  PublicHoliday,
} from '../types/leave';

// Leave requests (SPEC.md, "Leave Requests"), all under /api/leave.
export const leaveApi = {
  // GET /api/leave/balances?year=&userId=
  getBalances: async (year?: number, userId?: string): Promise<LeaveBalance> => {
    const response = await apiClient.get<LeaveBalance>('/leave/balances', { params: { year, userId } });
    return response.data;
  },

  // GET /api/leave/requests?scope=mine|team|all&status=&year=
  getRequests: async (scope: LeaveScope, options: { status?: LeaveStatus; year?: number } = {}): Promise<LeaveRequest[]> => {
    const response = await apiClient.get<LeaveRequest[]>('/leave/requests', {
      params: { scope, status: options.status, year: options.year },
    });
    return response.data;
  },

  // POST /api/leave/requests/preview: working days, balance after, warnings and errors, nothing saved.
  preview: async (dto: ApplyLeaveDTO): Promise<LeavePreview> => {
    const response = await apiClient.post<LeavePreview>('/leave/requests/preview', dto);
    return response.data;
  },

  // POST /api/leave/requests
  apply: async (dto: ApplyLeaveDTO): Promise<LeaveRequest> => {
    const response = await apiClient.post<LeaveRequest>('/leave/requests', dto);
    return response.data;
  },

  // POST /api/leave/requests/:id/approve | reject | cancel
  approve: async (id: string, note?: string): Promise<LeaveRequest> => {
    const response = await apiClient.post<LeaveRequest>(`/leave/requests/${id}/approve`, { note: note || null });
    return response.data;
  },
  reject: async (id: string, note: string): Promise<LeaveRequest> => {
    const response = await apiClient.post<LeaveRequest>(`/leave/requests/${id}/reject`, { note });
    return response.data;
  },
  cancel: async (id: string): Promise<LeaveRequest> => {
    const response = await apiClient.post<LeaveRequest>(`/leave/requests/${id}/cancel`);
    return response.data;
  },

  // GET /api/leave/approvals/count: whether I'm a leave approver, and the badge on "Leave Approvals".
  getApproverStatus: async (): Promise<ApproverStatus> => {
    const response = await apiClient.get<ApproverStatus>('/leave/approvals/count');
    return response.data;
  },

  // GET /api/leave/calendar?from=&to= (at most 62 days)
  getCalendar: async (from: string, to: string): Promise<LeaveCalendarEntry[]> => {
    const response = await apiClient.get<LeaveCalendarEntry[]>('/leave/calendar', { params: { from, to } });
    return response.data;
  },

  // GET /api/leave/report?year= (Super Admins)
  getReport: async (year: number): Promise<LeaveReportRow[]> => {
    const response = await apiClient.get<LeaveReportRow[]>('/leave/report', { params: { year } });
    return response.data;
  },

  // GET /api/leave/report/export?year=&format=xlsx|csv
  exportReport: async (year: number, format: 'xlsx' | 'csv'): Promise<{ blob: Blob; filename: string }> => {
    const response = await apiClient.get('/leave/report/export', {
      params: { year, format },
      responseType: 'blob',
      timeout: EXPORT_TIMEOUT_MS,
    });
    const contentDisposition = (response.headers['content-disposition'] as string) || '';
    const match = /filename=["']?([^"';]+)["']?/.exec(contentDisposition);
    return { blob: response.data as Blob, filename: match ? match[1] : `leave-report-${year}.${format}` };
  },

  // GET / PUT /api/leave/settings
  getSettings: async (): Promise<LeaveSettings> => {
    const response = await apiClient.get<LeaveSettings>('/leave/settings');
    return response.data;
  },
  updateSettings: async (settings: LeaveSettings): Promise<LeaveSettings> => {
    const response = await apiClient.put<LeaveSettings>('/leave/settings', settings);
    return response.data;
  },

  // /api/leave/holidays
  getHolidays: async (year: number): Promise<PublicHoliday[]> => {
    const response = await apiClient.get<PublicHoliday[]>('/leave/holidays', { params: { year } });
    return response.data;
  },
  createHoliday: async (holiday: Omit<PublicHoliday, 'id'>): Promise<PublicHoliday> => {
    const response = await apiClient.post<PublicHoliday>('/leave/holidays', holiday);
    return response.data;
  },
  updateHoliday: async (id: string, holiday: Omit<PublicHoliday, 'id'>): Promise<PublicHoliday> => {
    const response = await apiClient.put<PublicHoliday>(`/leave/holidays/${id}`, holiday);
    return response.data;
  },
  deleteHoliday: async (id: string): Promise<void> => {
    await apiClient.delete(`/leave/holidays/${id}`);
  },
};

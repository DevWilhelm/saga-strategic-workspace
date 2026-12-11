import React, { lazy } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from './context/AuthContext';
import { DashboardLayout } from './components/layout/DashboardLayout';
import { PermissionRoute } from './components/common/PermissionRoute';
import { CrmOnlyRoute, HomeRedirect } from './components/common/CrmOnlyRoute';
import { LoginPage } from './features/auth/pages/LoginPage';
import { FilterProvider } from './features/dashboard/context/FilterContext';
import { ProtectedRoute } from './features/auth/components/ProtectedRoute';

// Each page is its own chunk, downloaded when first opened, so the first load doesn't carry
// every page (and libraries such as the chart and spreadsheet code). The login page stays in the
// main bundle. DashboardLayout shows a placeholder while a page chunk loads.
const AccountListPage = lazy(() => import('./features/accounts/pages/AccountListPage').then((m) => ({ default: m.AccountListPage })));
const AccountDetailPage = lazy(() => import('./features/accounts/pages/AccountDetailPage').then((m) => ({ default: m.AccountDetailPage })));
const AccountFormPage = lazy(() => import('./features/accounts/pages/AccountFormPage').then((m) => ({ default: m.AccountFormPage })));
const BusinessLineListPage = lazy(() => import('./features/business-lines/pages/BusinessLineListPage').then((m) => ({ default: m.BusinessLineListPage })));
const UserListPage = lazy(() => import('./features/users/pages/UserListPage').then((m) => ({ default: m.UserListPage })));
const UserFormPage = lazy(() => import('./features/users/pages/UserFormPage').then((m) => ({ default: m.UserFormPage })));
const ProfilePage = lazy(() => import('./features/users/pages/ProfilePage').then((m) => ({ default: m.ProfilePage })));
const ContactListPage = lazy(() => import('./features/contacts/pages/ContactListPage').then((m) => ({ default: m.ContactListPage })));
const ContactDetailPage = lazy(() => import('./features/contacts/pages/ContactDetailPage').then((m) => ({ default: m.ContactDetailPage })));
const ContactFormPage = lazy(() => import('./features/contacts/pages/ContactFormPage').then((m) => ({ default: m.ContactFormPage })));
const NotFoundPage = lazy(() => import('./pages/NotFoundPage').then((m) => ({ default: m.NotFoundPage })));
const DashboardPage = lazy(() => import('./features/dashboard/pages/DashboardPage').then((m) => ({ default: m.DashboardPage })));
const CategoryListPage = lazy(() => import('./features/categories/pages/CategoryListPage').then((m) => ({ default: m.CategoryListPage })));
const SubCategoryListPage = lazy(() => import('./features/sub-categories/pages/SubCategoryListPage').then((m) => ({ default: m.SubCategoryListPage })));
const ServiceListPage = lazy(() => import('./features/services/pages/ServiceListPage').then((m) => ({ default: m.ServiceListPage })));
const FollowUpListPage = lazy(() => import('./features/follow-ups/pages/FollowUpListPage').then((m) => ({ default: m.FollowUpListPage })));
const PipelinePage = lazy(() => import('./features/pipeline/pages/PipelinePage').then((m) => ({ default: m.PipelinePage })));
const MyLeavePage = lazy(() => import('./features/leave/pages/MyLeavePage').then((m) => ({ default: m.MyLeavePage })));
const LeaveApprovalsPage = lazy(() => import('./features/leave/pages/LeaveApprovalsPage').then((m) => ({ default: m.LeaveApprovalsPage })));
const TeamCalendarPage = lazy(() => import('./features/leave/pages/TeamCalendarPage').then((m) => ({ default: m.TeamCalendarPage })));
const LeaveReportPage = lazy(() => import('./features/leave/pages/LeaveReportPage').then((m) => ({ default: m.LeaveReportPage })));
const LeaveSettingsPage = lazy(() => import('./features/leave/pages/LeaveSettingsPage').then((m) => ({ default: m.LeaveSettingsPage })));
const MyDayPage = lazy(() => import('./features/work/pages/MyDayPage').then((m) => ({ default: m.MyDayPage })));
const DailyCallPage = lazy(() => import('./features/work/pages/DailyCallPage').then((m) => ({ default: m.DailyCallPage })));
const TasksPage = lazy(() => import('./features/work/pages/TasksPage').then((m) => ({ default: m.TasksPage })));
const ProjectsPage = lazy(() => import('./features/work/pages/ProjectsPage').then((m) => ({ default: m.ProjectsPage })));
const ProjectDetailPage = lazy(() => import('./features/work/pages/ProjectDetailPage').then((m) => ({ default: m.ProjectDetailPage })));
const WorkSettingsPage = lazy(() => import('./features/work/pages/WorkSettingsPage').then((m) => ({ default: m.WorkSettingsPage })));
const DocumentsPage = lazy(() => import('./features/documents/pages/DocumentsPage').then((m) => ({ default: m.DocumentsPage })));
const FileListPage = lazy(() => import('./features/files/pages/FileListPage').then((m) => ({ default: m.FileListPage })));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

export const App: React.FC = () => {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route element={<ProtectedRoute />}>
              <Route element={<DashboardLayout />}>
                {/* CRM pages: not for leave-only users (SPEC.md, section 10). */}
                <Route path="/" element={<HomeRedirect />} />
                <Route element={<CrmOnlyRoute />}>
                <Route
                  path="/dashboard"
                  element={
                    <PermissionRoute action="dashboard.view">
                      <FilterProvider>
                        <DashboardPage />
                      </FilterProvider>
                    </PermissionRoute>
                  }
                />
                {/* Accounts Module Routes */}
                <Route path="/accounts" element={<AccountListPage />} />
                <Route path="/accounts/new" element={<AccountFormPage />} />
                <Route path="/accounts/:id" element={<AccountDetailPage />} />
                <Route path="/accounts/:id/edit" element={<AccountFormPage />} />
                {/* The Services page's old address, for existing bookmarks */}
                <Route path="/business-lines" element={<Navigate to="/settings/services" replace />} />
                {/* Contacts Module Routes */}
                <Route path="/contacts" element={<ContactListPage />} />
                <Route path="/contacts/new" element={<ContactFormPage />} />
                <Route path="/contacts/:id" element={<ContactDetailPage />} />
                <Route path="/contacts/:id/edit" element={<ContactFormPage />} />
                <Route
                  path="/pipeline"
                  element={
                    <PermissionRoute action="pipeline.view">
                      <PipelinePage key="general" />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/fa-pipeline"
                  element={
                    <PermissionRoute action="pipeline.view">
                      <PipelinePage key="fa" pipeline="FA" />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/users"
                  element={
                    <PermissionRoute action="user.manage">
                      <UserListPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/users/new"
                  element={
                    <PermissionRoute action="user.manage">
                      <UserFormPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/users/:id/edit"
                  element={
                    <PermissionRoute action="user.manage">
                      <UserFormPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/settings/categories"
                  element={
                    <PermissionRoute action="lookup.manage">
                      <CategoryListPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/settings/sub-categories"
                  element={
                    <PermissionRoute action="lookup.manage">
                      <SubCategoryListPage />
                    </PermissionRoute>
                  }
                />
                {/* On screen, business lines are Services and services are Industries. */}
                <Route
                  path="/settings/services"
                  element={
                    <PermissionRoute action="businessLine.view">
                      <BusinessLineListPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/settings/industries"
                  element={
                    <PermissionRoute action="lookup.manage">
                      <ServiceListPage />
                    </PermissionRoute>
                  }
                />
                <Route path="/follow-ups" element={<FollowUpListPage />} />
                <Route path="/files" element={<FileListPage />} />
                </Route>
                {/* For everyone, leave-only users included. */}
                <Route path="/profile" element={<ProfilePage />} />
                {/* Work Plan (SPEC.md, section 12) */}
                <Route path="/work" element={<MyDayPage />} />
                <Route path="/work/call" element={<DailyCallPage />} />
                <Route path="/work/tasks" element={<TasksPage />} />
                <Route path="/work/projects" element={<ProjectsPage />} />
                <Route path="/work/projects/:id" element={<ProjectDetailPage />} />
                <Route path="/work/settings" element={<WorkSettingsPage />} />
                {/* Documents (SPEC.md, section 11) */}
                <Route path="/documents" element={<DocumentsPage />} />
                {/* Leave requests (SPEC.md) */}
                <Route
                  path="/leave"
                  element={
                    <PermissionRoute action="leave.apply">
                      <MyLeavePage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/leave/approvals"
                  element={
                    <PermissionRoute action="leave.apply">
                      <LeaveApprovalsPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/leave/calendar"
                  element={
                    <PermissionRoute action="leave.apply">
                      <TeamCalendarPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/leave/report"
                  element={
                    <PermissionRoute action="leave.report">
                      <LeaveReportPage />
                    </PermissionRoute>
                  }
                />
                <Route
                  path="/leave/settings"
                  element={
                    <PermissionRoute action="leave.settings">
                      <LeaveSettingsPage />
                    </PermissionRoute>
                  }
                />
                <Route path="*" element={<NotFoundPage />} />
              </Route>
            </Route>
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
};

export default App;

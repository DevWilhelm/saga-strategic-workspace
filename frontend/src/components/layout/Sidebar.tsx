import React from 'react';
import { NavLink } from 'react-router-dom';
import {
  LayoutDashboard,
  Building2,
  Users,
  TrendingUp,
  Clock,
  X,
  BriefcaseBusiness,
  UserCog,
  Tags,
  ListTree,
  Handshake,
  Network,
  FolderOpen,
  Landmark,
  CalendarDays,
  ClipboardCheck,
  CalendarRange,
  BarChart3,
  Settings2,
  FolderSearch,
  Sun,
  Users2,
  ListTodo,
  FolderKanban,
  SlidersHorizontal,
} from 'lucide-react';
import { APP_NAME, APP_TAGLINE } from '../../constants/app';
import { usePermissions } from '../../auth/permissions';
import { useAuth } from '../../context/AuthContext';
import type { PermissionAction } from '../../constants/users';
import { useLeaveApproverStatus } from '../../features/leave/hooks/useLeave';
import { useTaskCount } from '../../features/work/hooks/useWork';

interface SidebarProps {
  isOpen: boolean;
  onClose: () => void;
}

interface NavItem {
  name: string;
  to: string;
  icon: React.ComponentType<{ className?: string }>;
  requiredAction?: PermissionAction;
}

const baseNavItems: NavItem[] = [
  { name: 'Dashboard', to: '/dashboard', icon: LayoutDashboard },
  { name: 'Accounts', to: '/accounts', icon: Building2 },
  { name: 'Contacts', to: '/contacts', icon: Users },
  { name: 'Pipeline', to: '/pipeline', icon: TrendingUp, requiredAction: 'pipeline.view' },
  { name: 'FA Pipeline', to: '/fa-pipeline', icon: Landmark, requiredAction: 'pipeline.view' },
  { name: 'Follow-ups', to: '/follow-ups', icon: Clock },
  { name: 'Files & Assets', to: '/files', icon: FolderOpen },
  { name: 'Users', to: '/users', icon: UserCog, requiredAction: 'user.manage' },
  { name: 'Categories', to: '/settings/categories', icon: Tags, requiredAction: 'lookup.manage' },
  { name: 'Sub-categories', to: '/settings/sub-categories', icon: ListTree, requiredAction: 'lookup.manage' },
  // On screen and in page URLs, business lines are "Services" and services are
  // "Industries". The code, API and database keep the old names.
  {
    name: 'Services',
    to: '/settings/services',
    icon: Network,
    requiredAction: 'businessLine.view',
  },
  { name: 'Industries', to: '/settings/industries', icon: Handshake, requiredAction: 'lookup.manage' },
];

// Leave requests (SPEC.md), shown as their own group under the CRM items.
const leaveNavItems: NavItem[] = [
  { name: 'My Leave', to: '/leave', icon: CalendarDays, requiredAction: 'leave.apply' },
  // Shown only to the two leave approvers (section 9); see `visibleLeave` below.
  { name: 'Leave Approvals', to: '/leave/approvals', icon: ClipboardCheck, requiredAction: 'leave.apply' },
  { name: 'Team Calendar', to: '/leave/calendar', icon: CalendarRange, requiredAction: 'leave.apply' },
  { name: 'Leave Report', to: '/leave/report', icon: BarChart3, requiredAction: 'leave.report' },
  { name: 'Leave Settings', to: '/leave/settings', icon: Settings2, requiredAction: 'leave.settings' },
];

// Work Plan (SPEC.md, section 12): for everyone, leave-only users included. Settings is for Super Admins.
const workNavItems: NavItem[] = [
  { name: 'My Day', to: '/work', icon: Sun },
  { name: 'Daily Call', to: '/work/call', icon: Users2 },
  { name: 'Tasks', to: '/work/tasks', icon: ListTodo },
  { name: 'Projects', to: '/work/projects', icon: FolderKanban },
  { name: 'Work Plan Settings', to: '/work/settings', icon: SlidersHorizontal },
];

// Documents (SPEC.md, section 11): for everyone, leave-only users included.
const documentNavItems: NavItem[] = [{ name: 'Documents', to: '/documents', icon: FolderSearch }];

export const Sidebar: React.FC<SidebarProps> = ({ isOpen, onClose }) => {
  const { can } = usePermissions();
  const { user } = useAuth();

  const visible = (item: NavItem) => !item.requiredAction || can(item.requiredAction);
  // Every item above the Leave group is CRM: none for leave-only users (SPEC.md, section 10).
  const navItems = baseNavItems.filter(visible).filter(() => user?.crmAccess !== false);
  const approver = useLeaveApproverStatus(can('leave.apply'));
  const leaveItems = leaveNavItems.filter(
    (item) => visible(item) && (item.to !== '/leave/approvals' || !!approver.data?.approverStep)
  );
  const workItems = workNavItems.filter((item) => item.to !== '/work/settings' || user?.role === 'SUPER_ADMIN');
  const taskCount = useTaskCount(!!user);
  const badgeFor = (item: NavItem) =>
    item.to === '/leave/approvals' ? approver.data?.pending ?? 0 : item.to === '/work/tasks' ? taskCount.data?.overdue ?? 0 : 0;
  // Group headings, by the index of each group's first item.
  const headings = new Map<number, string>();
  if (leaveItems.length) headings.set(navItems.length, 'Leave');
  headings.set(navItems.length + leaveItems.length, 'Work Plan');
  headings.set(navItems.length + leaveItems.length + workItems.length, 'Documents');
  return (
    <>
      {/* Mobile backdrop */}
      {isOpen && (
        <div
          role="button"
          tabIndex={0}
          aria-label="Close sidebar"
          onClick={onClose}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') onClose();
          }}
          className="fixed inset-0 z-40 bg-[var(--sidebar)] opacity-50 md:hidden"
        />
      )}

      {/* Sidebar container */}
      <aside
        className={`fixed top-0 bottom-0 left-0 z-40 flex w-64 h-screen flex-col bg-[var(--sidebar)] text-[var(--sidebar-text)] transition-transform duration-200 ease-in-out ${
          isOpen ? 'translate-x-0' : '-translate-x-full'
        } md:translate-x-0`}
      >
        {/* Brand header */}
        <div className="flex h-16 items-center justify-between border-b border-white/10 px-6">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-white/10 text-[var(--sidebar-selected)] shadow-xs">
              <BriefcaseBusiness className="h-5 w-5" />
            </div>
            <div>
              <div className="flex items-center gap-1.5 font-bold tracking-tight text-[var(--sidebar-text)]">
                <span>{APP_NAME}</span>
                <span className="h-1.5 w-1.5 rounded-full bg-[var(--sidebar-selected)]" />
              </div>
              <p className="text-[10px] tracking-widest text-[var(--sidebar-text)] opacity-60 uppercase">
                {APP_TAGLINE}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="rounded p-1 text-[var(--sidebar-text)] opacity-70 hover:opacity-100 md:hidden"
            aria-label="Close menu"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Navigation list */}
        <nav className="flex-1 space-y-1.5 overflow-y-auto px-3 py-6" aria-label="Main Navigation">
          {[...navItems, ...leaveItems, ...workItems, ...documentNavItems].map((item, index) => {
            const Icon = item.icon;
            const badge = badgeFor(item);
            return (
              <React.Fragment key={item.to}>
              {headings.has(index) && (
                <p className="px-3.5 pt-4 pb-1 text-[10px] font-semibold tracking-widest uppercase text-[var(--sidebar-text)] opacity-50">
                  {headings.get(index)}
                </p>
              )}
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === '/work'}
                onClick={() => {
                  if (window.innerWidth < 768) {
                    onClose();
                  }
                }}
                className={({ isActive }) =>
                  `flex items-center gap-3 px-3.5 py-2.5 text-sm font-medium transition-colors border-l-4 rounded-r-md ${
                    isActive
                      ? 'border-[var(--sidebar-selected)] bg-white/5 text-[var(--sidebar-text)] font-semibold'
                      : 'border-transparent text-[var(--sidebar-text)] opacity-75 hover:bg-white/5 dark:hover:bg-slate-800/5 hover:opacity-100'
                  }`
                }
              >
                {({ isActive }) => (
                  <>
                    <Icon className={`h-4 w-4 shrink-0 ${isActive ? 'text-[var(--sidebar-selected)]' : 'text-current'}`} />
                    <span>{item.name}</span>
                    {badge > 0 && (
                      <span
                        className="ml-auto rounded-full bg-[var(--sidebar-selected)] px-1.5 py-0.5 text-[10px] font-bold text-[var(--sidebar)]"
                        aria-label={item.to === '/work/tasks' ? `${badge} overdue` : `${badge} waiting`}
                      >
                        {badge}
                      </span>
                    )}
                  </>
                )}
              </NavLink>
              </React.Fragment>
            );
          })}
        </nav>

        {/* Footer info in sidebar */}
        <div className="border-t border-white/10 p-4">
          <div className="rounded-lg bg-white/5 p-3 text-xs">
            <p className="font-semibold text-[var(--sidebar-text)]">SAGASIA Advisory Portal</p>
            <p className="mt-0.5 text-[var(--sidebar-text)] opacity-60">Spring REST &bull; v1.0</p>
          </div>
        </div>
      </aside>
    </>
  );
};

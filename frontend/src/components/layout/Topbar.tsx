import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Menu, ChevronDown, User as UserIcon, LogOut } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import type { UserRole } from '../../constants/users';

interface TopbarProps {
  onToggleSidebar: () => void;
}

export const Topbar: React.FC<TopbarProps> = ({ onToggleSidebar }) => {
  const { user, logout } = useAuth();
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);
  const navigate = useNavigate();

  // Close dropdown on click outside
  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setDropdownOpen(false);
      }
    }
    if (dropdownOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [dropdownOpen]);

  const getRoleBadgeClasses = (role?: UserRole) => {
    switch (role) {
      case 'SUPER_ADMIN':
        return 'bg-[var(--sidebar)] text-[var(--sidebar-selected)] shadow-xs';
      case 'ADMIN':
        return 'bg-[var(--sidebar)] text-[var(--sidebar-text)]';
      case 'MEMBER':
        return 'bg-[var(--status-info-bg)] text-[var(--status-info-text)]';
      default:
        return 'bg-[var(--background)] text-[var(--text-secondary)]';
    }
  };

  const initials = user?.name
    ? user.name
        .split(' ')
        .map((n) => n[0])
        .join('')
        .toUpperCase()
    : 'U';

  return (
    <header className="sticky top-0 z-30 flex h-16 w-full items-center justify-between border-b border-[var(--border)] bg-[var(--surface)] px-4 sm:px-6 shadow-xs">
      <div className="flex items-center gap-3">
        {/* Mobile menu button */}
        <button
          type="button"
          onClick={onToggleSidebar}
          className="rounded-lg p-2 text-[var(--text)] opacity-70 hover:opacity-100 hover:bg-[var(--background)] md:hidden cursor-pointer"
          aria-label="Open sidebar"
        >
          <Menu className="h-5 w-5" />
        </button>

        <div className="flex items-center gap-2">
          <span className="text-xs font-semibold px-2.5 py-1 rounded-md bg-[var(--tag-bg)] text-[var(--tag-text)]">
            CRM Workspace
          </span>
        </div>
      </div>

      {/* Right side: User menu & Dev Switcher */}
      <div className="relative" ref={dropdownRef}>
        <button
          type="button"
          onClick={() => setDropdownOpen((prev) => !prev)}
          className="flex items-center gap-2.5 rounded-lg p-1.5 hover:bg-[var(--background)] transition-colors cursor-pointer border border-transparent hover:border-[var(--border)]"
          aria-expanded={dropdownOpen}
          aria-haspopup="true"
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[var(--sidebar)] text-[var(--sidebar-text)] text-xs font-bold shadow-xs overflow-hidden border border-[var(--border)] select-none">
            {user?.photoUrl ? (
              <img src={user.photoUrl} alt={user?.name || 'User'} className="h-full w-full object-cover" />
            ) : (
              initials
            )}
          </div>
          <div className="hidden sm:block text-left">
            <p className="text-xs font-semibold leading-none text-[var(--text)]">{user?.name || 'Loading...'}</p>
            <div className="flex items-center gap-1.5 mt-1">
              <span
                className={`inline-block px-1.5 py-0.5 rounded text-[10px] font-bold tracking-wider uppercase ${getRoleBadgeClasses(
                  user?.role
                )}`}
              >
                {user?.role || 'MEMBER'}
              </span>
            </div>
          </div>
          <ChevronDown className="h-4 w-4 text-[var(--text-secondary)] opacity-70" />
        </button>

        {/* Dropdown Card */}
        {dropdownOpen && (
          <div className="absolute right-0 mt-2 w-72 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-2 shadow-lg z-50 animate-in fade-in zoom-in-95 duration-100">
            {/* User Header */}
            <div className="border-b border-[var(--border)] p-3">
              <div className="flex items-center justify-between">
                <p className="text-sm font-bold text-[var(--text)]">{user?.name}</p>
                <span
                  className={`px-2 py-0.5 rounded text-[10px] font-bold tracking-wider uppercase ${getRoleBadgeClasses(
                    user?.role
                  )}`}
                >
                  {user?.role}
                </span>
              </div>
              <p className="text-xs text-[var(--text-secondary)] mt-0.5">@{user?.username}</p>
            </div>

            {/* Profile Action */}
            <div className="pt-1">
              <button
                type="button"
                onClick={() => {
                  setDropdownOpen(false);
                  navigate('/profile');
                }}
                className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-xs font-medium text-[var(--text)] hover:bg-[var(--background)] transition-colors cursor-pointer"
              >
                <UserIcon className="h-4 w-4 text-[var(--text-secondary)]" />
                <span>My Profile &amp; Password</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  setDropdownOpen(false);
                  logout();
                  navigate('/login', { replace: true });
                }}
                className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-xs font-medium text-[var(--status-overdue-text)] hover:bg-[var(--status-overdue-bg)] transition-colors cursor-pointer"
              >
                <LogOut className="h-4 w-4" />
                <span>Sign out</span>
              </button>
            </div>
          </div>
        )}
      </div>
    </header>
  );
};

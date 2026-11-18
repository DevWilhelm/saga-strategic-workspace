import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Topbar } from '../../components/layout/Topbar';
import { AuthProvider } from '../../context/AuthContext';
import { THEME_STORAGE_KEY, initTheme, resolveTheme, setThemePreference } from '../theme';

let systemIsDark = false;
const queryListeners = new Set<() => void>();

const isDark = () => document.documentElement.classList.contains('dark');

describe('theme', () => {
  beforeEach(() => {
    systemIsDark = false;
    queryListeners.clear();
    window.matchMedia = vi.fn().mockImplementation(() => ({
      get matches() {
        return systemIsDark;
      },
      addEventListener: (_: string, listener: () => void) => queryListeners.add(listener),
      removeEventListener: (_: string, listener: () => void) => queryListeners.delete(listener),
    }));
    localStorage.clear();
    initTheme();
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
  });

  it('resolves system to what the computer uses', () => {
    expect(resolveTheme('system', true)).toBe('dark');
    expect(resolveTheme('system', false)).toBe('light');
    expect(resolveTheme('light', true)).toBe('light');
    expect(resolveTheme('dark', false)).toBe('dark');
  });

  it('follows the computer by default, including when it changes', () => {
    expect(isDark()).toBe(false);
    systemIsDark = true;
    queryListeners.forEach((listener) => listener());
    expect(isDark()).toBe(true);
  });

  it('keeps an explicit choice when the computer changes, and saves it', () => {
    setThemePreference('light');
    systemIsDark = true;
    queryListeners.forEach((listener) => listener());
    expect(isDark()).toBe(false);
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light');

    setThemePreference('dark');
    expect(isDark()).toBe(true);
  });

  it('applies a saved choice at startup and ignores a bad saved value', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'dark');
    initTheme();
    expect(isDark()).toBe(true);

    localStorage.setItem(THEME_STORAGE_KEY, 'purple');
    initTheme();
    expect(isDark()).toBe(false);
  });

  it('follows a choice made in another tab', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'dark');
    act(() => {
      window.dispatchEvent(new StorageEvent('storage', { key: THEME_STORAGE_KEY }));
    });
    expect(isDark()).toBe(true);
  });

  it('switches from the profile menu, with the choice marked', async () => {
    const user = userEvent.setup();
    render(
      <QueryClientProvider client={new QueryClient()}>
        <AuthProvider>
          <MemoryRouter>
            <Topbar onToggleSidebar={() => {}} />
          </MemoryRouter>
        </AuthProvider>
      </QueryClientProvider>
    );

    await user.click(screen.getByRole('button', { expanded: false }));
    expect(screen.getByRole('radio', { name: 'System' })).toBeChecked();

    await user.click(screen.getByRole('radio', { name: 'Dark' }));
    expect(isDark()).toBe(true);
    expect(screen.getByRole('radio', { name: 'Dark' })).toBeChecked();

    await user.click(screen.getByRole('radio', { name: 'Light' }));
    expect(isDark()).toBe(false);
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light');
  });
});

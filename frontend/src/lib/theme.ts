import { useSyncExternalStore } from 'react';

// Light, dark or follow the computer. The choice is saved per browser, not per
// user, and dark mode is the .dark class on <html> (see styles/theme.css).
// index.html repeats the first-paint part of this so pages don't flash white.

export const THEME_PREFERENCES = ['light', 'dark', 'system'] as const;
export type ThemePreference = (typeof THEME_PREFERENCES)[number];

export const THEME_STORAGE_KEY = 'crm.theme';

const isPreference = (value: unknown): value is ThemePreference =>
  THEME_PREFERENCES.includes(value as ThemePreference);

const readSaved = (): ThemePreference => {
  try {
    const saved = window.localStorage.getItem(THEME_STORAGE_KEY);
    return isPreference(saved) ? saved : 'system';
  } catch {
    return 'system'; // Storage can be blocked; the choice then lasts until reload.
  }
};

let preference: ThemePreference = readSaved();
const listeners = new Set<() => void>();

// jsdom and very old browsers have no matchMedia.
const darkQuery = () =>
  typeof window.matchMedia === 'function' ? window.matchMedia('(prefers-color-scheme: dark)') : null;

export const resolveTheme = (choice: ThemePreference, systemIsDark: boolean): 'light' | 'dark' =>
  choice === 'system' ? (systemIsDark ? 'dark' : 'light') : choice;

const apply = () => {
  const resolved = resolveTheme(preference, darkQuery()?.matches ?? false);
  document.documentElement.classList.toggle('dark', resolved === 'dark');
};

const update = (next: ThemePreference) => {
  preference = next;
  apply();
  listeners.forEach((listener) => listener());
};

export const setThemePreference = (next: ThemePreference) => {
  try {
    window.localStorage.setItem(THEME_STORAGE_KEY, next);
  } catch {
    // Still applies for this visit.
  }
  update(next);
};

// Call once at startup: applies the saved choice, then follows changes to the
// computer's setting and to the choice made in another tab.
export const initTheme = () => {
  update(readSaved());
  darkQuery()?.addEventListener('change', apply);
  window.addEventListener('storage', (event) => {
    if (event.key === THEME_STORAGE_KEY) update(readSaved());
  });
};

const subscribe = (listener: () => void) => {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
};

export const useThemePreference = () => useSyncExternalStore(subscribe, () => preference);

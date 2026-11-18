const ACCESS_TOKEN_KEY = 'crm.accessToken';
const REFRESH_TOKEN_KEY = 'crm.refreshToken';

const sessionExpiredListeners = new Set<() => void>();

export const tokenStore = {
  getAccessToken: (): string | null => {
    try {
      return sessionStorage.getItem(ACCESS_TOKEN_KEY);
    } catch {
      return null;
    }
  },

  setAccessToken: (token: string) => {
    try {
      sessionStorage.setItem(ACCESS_TOKEN_KEY, token);
    } catch {
      // Storage blocked (private mode, policy): the session just won't survive a reload.
    }
  },

  getRefreshToken: (): string | null => {
    try {
      return sessionStorage.getItem(REFRESH_TOKEN_KEY);
    } catch {
      return null;
    }
  },

  setRefreshToken: (token: string) => {
    try {
      sessionStorage.setItem(REFRESH_TOKEN_KEY, token);
    } catch {
      // Storage blocked.
    }
  },

  setTokens: (accessToken: string, refreshToken?: string) => {
    tokenStore.setAccessToken(accessToken);
    if (refreshToken) {
      tokenStore.setRefreshToken(refreshToken);
    }
  },

  clear: () => {
    try {
      sessionStorage.removeItem(ACCESS_TOKEN_KEY);
      sessionStorage.removeItem(REFRESH_TOKEN_KEY);
    } catch {
      // Nothing stored.
    }
  },

  onSessionExpired: (listener: () => void): (() => void) => {
    sessionExpiredListeners.add(listener);
    return () => {
      sessionExpiredListeners.delete(listener);
    };
  },

  notifySessionExpired: () => {
    sessionExpiredListeners.forEach((listener) => listener());
  },
};

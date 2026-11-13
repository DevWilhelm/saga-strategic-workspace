import axios from 'axios';
import { tokenStore } from './tokenStore';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';

/** Exports build a whole spreadsheet on the server, so they get longer than the default 10 s. */
export const EXPORT_TIMEOUT_MS = 120_000;

/** Reads a Blob as text; falls back to FileReader where Blob.text() is missing (jsdom). */
export const readBlobText = (blob: Blob): Promise<string> =>
  typeof blob.text === 'function'
    ? blob.text()
    : new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(String(reader.result ?? ''));
        reader.onerror = () => reject(reader.error);
        reader.readAsText(blob);
      });

export const apiClient = axios.create({
  baseURL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 10000,
});

// Every request carries the signed-in user's token.
apiClient.interceptors.request.use((config) => {
  const token = tokenStore.getAccessToken();
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

const isAuthEndpoint = (url?: string) => !!url && url.includes('/auth/');

let isRefreshing = false;
let failedQueue: Array<{
  resolve: (token: string) => void;
  reject: (err: unknown) => void;
}> = [];

const processQueue = (error: unknown, token: string | null = null) => {
  failedQueue.forEach((prom) => {
    if (token) {
      prom.resolve(token);
    } else {
      prom.reject(error);
    }
  });
  failedQueue = [];
};

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;

    // Handle token expiration & refresh
    if (
      error.response?.status === 401 &&
      !originalRequest?._retry &&
      !isAuthEndpoint(originalRequest?.url)
    ) {
      const refreshToken = tokenStore.getRefreshToken();
      if (refreshToken) {
        if (isRefreshing) {
          return new Promise((resolve, reject) => {
            failedQueue.push({ resolve, reject });
          })
            .then((token) => {
              if (originalRequest.headers) {
                originalRequest.headers.Authorization = `Bearer ${token}`;
              }
              return apiClient(originalRequest);
            })
            .catch((err) => Promise.reject(err));
        }

        originalRequest._retry = true;
        isRefreshing = true;

        try {
          const refreshUrl = `${baseURL.replace(/\/$/, '')}/auth/refresh`;
          const response = await axios.post(
            refreshUrl,
            { refreshToken },
            {
              headers: { 'Content-Type': 'application/json' },
              timeout: 10000,
            }
          );

          const { accessToken, refreshToken: newRefreshToken } = response.data;
          tokenStore.setTokens(accessToken, newRefreshToken);
          processQueue(null, accessToken);

          if (originalRequest.headers) {
            originalRequest.headers.Authorization = `Bearer ${accessToken}`;
          }
          return apiClient(originalRequest);
        } catch (refreshErr) {
          processQueue(refreshErr, null);
          tokenStore.clear();
          tokenStore.notifySessionExpired();
          return Promise.reject(refreshErr);
        } finally {
          isRefreshing = false;
        }
      } else if (tokenStore.getAccessToken()) {
        tokenStore.clear();
        tokenStore.notifySessionExpired();
      }
    }

    let data = error.response?.data;
    // File downloads ask for a Blob, so an error body arrives as a Blob too: read it as JSON.
    if (typeof Blob !== 'undefined' && data instanceof Blob) {
      try {
        data = JSON.parse(await readBlobText(data));
      } catch {
        data = undefined;
      }
    }
    // Spring's { message } or the contract's { error: { message } } (used by some mocks).
    const message = data?.message || data?.error?.message || error.message || 'Request failed';
    const enhancedError = new Error(message) as Error & {
      code?: string;
      response?: typeof error.response;
      errors?: Array<{ field: string; message: string }>;
    };
    enhancedError.code = error.code;
    enhancedError.response = error.response;
    if (data?.errors) {
      enhancedError.errors = data.errors;
    }
    return Promise.reject(enhancedError);
  }
);

import { apiClient } from './client';
import { tokenStore } from './tokenStore';
import type { LoginRequest, LoginResponse } from '../types/auth';

export const authApi = {
  // POST /api/auth/login: stores the access token and refresh token for this tab.
  login: async (credentials: LoginRequest): Promise<LoginResponse> => {
    const response = await apiClient.post<LoginResponse>('/auth/login', credentials);
    tokenStore.setTokens(response.data.accessToken, response.data.refreshToken);
    return response.data;
  },

  refresh: async (refreshToken: string): Promise<LoginResponse> => {
    const response = await apiClient.post<LoginResponse>('/auth/refresh', { refreshToken });
    tokenStore.setTokens(response.data.accessToken, response.data.refreshToken);
    return response.data;
  },

  // The backend has no logout endpoint (tokens are stateless), so signing out
  // just forgets the tokens in this tab.
  logout: () => {
    tokenStore.clear();
  },

  hasSession: (): boolean => tokenStore.getAccessToken() !== null,
};

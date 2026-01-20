/**
 * Auth Service - Authentication operations
 * SRS v2.2: RF-07 (Magic Link authentication)
 */

import apiService from './api.service';
import type {
  MagicLinkRequest,
  MagicLinkResponse,
  AuthTokenResponse,
  UserResponse,
} from '@/lib/types/api.types';

class AuthService {
  private readonly basePath = '/auth';

  async sendMagicLink(request: MagicLinkRequest): Promise<MagicLinkResponse> {
    return apiService.post<MagicLinkResponse>(`${this.basePath}/magic-link`, request);
  }

  async verifyMagicLink(token: string): Promise<AuthTokenResponse> {
    const response = await apiService.post<AuthTokenResponse>(
      `${this.basePath}/magic-link/verify`,
      { token }
    );
    
    // Store token in API service
    apiService.setToken(response.accessToken);
    
    return response;
  }

  async getCurrentUser(): Promise<UserResponse> {
    return apiService.get<UserResponse>(`${this.basePath}/me`);
  }

  async logout(): Promise<void> {
    try {
      await apiService.post(`${this.basePath}/logout`);
    } finally {
      // Always clear token even if API call fails
      apiService.setToken(null);
      if (typeof window !== 'undefined') {
        localStorage.removeItem('auth_token');
        localStorage.removeItem('user');
      }
    }
  }

  async refreshToken(): Promise<AuthTokenResponse> {
    const response = await apiService.post<AuthTokenResponse>(`${this.basePath}/refresh`);
    apiService.setToken(response.accessToken);
    return response;
  }

  // Helper: Get current token (SECURITY: null-safe)
  getToken(): string | null {
    if (typeof window !== 'undefined') {
      return localStorage.getItem('auth_token');
    }
    return null;
  }

  // Helper: Check if token is expired
  isTokenExpired(token: string): boolean {
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return payload.exp * 1000 < Date.now();
    } catch {
      return true;
    }
  }
}

export const authService = new AuthService();
export default authService;

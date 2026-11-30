/**
 * API Service - Base HTTP Client
 * Best Practice: Centralized API configuration with interceptors
 * Handles: Auth tokens, error handling, request/response transformation
 */

import { envConfig } from '@/lib/config/env.config';
import type {
  ApiErrorResponse,
  AuthTokenResponse,
  PaginatedResponse,
} from '@/lib/types/api.types';

export class ApiError extends Error {
  constructor(
    public status: number,
    public error: string,
    public details?: ApiErrorResponse
  ) {
    super(error);
    this.name = 'ApiError';
  }
}

class ApiService {
  private baseURL: string;
  private token: string | null = null;

  constructor(baseURL: string) {
    this.baseURL = baseURL;
    // Load token from localStorage on init (try both 'auth_token' and 'token')
    if (typeof window !== 'undefined') {
      this.token = localStorage.getItem('auth_token') || localStorage.getItem('token');
    }
  }

  setToken(token: string | null) {
    this.token = token;
    if (typeof window !== 'undefined') {
      if (token) {
        localStorage.setItem('auth_token', token);
      } else {
        localStorage.removeItem('auth_token');
      }
    }
  }

  getToken(): string | null {
    return this.token;
  }

  getBaseURL(): string {
    return this.baseURL;
  }

  private isTokenExpired(token: string): boolean {
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return payload.exp * 1000 < Date.now();
    } catch {
      return true;
    }
  }

  private async ensureValidToken(): Promise<void> {
    if (this.token && this.isTokenExpired(this.token)) {
      // Token expired, clear it
      this.setToken(null);
      throw new ApiError(401, 'Session expired. Please log in again.');
    }
  }

  private async request<T>(
    endpoint: string,
    options: RequestInit = {}
  ): Promise<T> {
    // Validate token before request
    await this.ensureValidToken();

    const url = `${this.baseURL}${endpoint}`;

    const headers: Record<string, string> = {};

    // Add content type for non-FormData requests
    if (!(options.body instanceof FormData)) {
      headers['Content-Type'] = 'application/json';
    }

    // Merge custom headers
    if (options.headers) {
      Object.assign(headers, options.headers);
    }

    // Add auth token if available
    if (this.token) {
      headers['Authorization'] = `Bearer ${this.token}`;
    }

    // Remove undefined Content-Type
    if (headers['Content-Type'] === undefined) {
      delete headers['Content-Type'];
    }

    try {
      const response = await fetch(url, {
        ...options,
        headers,
      });

      // Handle non-OK responses
      if (!response.ok) {
        const errorData: ApiErrorResponse = await response.json().catch(() => ({
          status: response.status,
          error: response.statusText,
          message: 'An error occurred',
          path: endpoint,
          timestamp: new Date().toISOString(),
        }));

        throw new ApiError(
          response.status,
          errorData.message || response.statusText,
          errorData
        );
      }

      // Handle 204 No Content
      if (response.status === 204) {
        return {} as T;
      }

      return await response.json();
    } catch (error) {
      if (error instanceof ApiError) {
        throw error;
      }

      // Network or other errors
      throw new ApiError(
        0,
        error instanceof Error ? error.message : 'Network error occurred'
      );
    }
  }

  async get<T>(endpoint: string, params?: Record<string, any>): Promise<T> {
    const queryString = params
      ? '?' + new URLSearchParams(params).toString()
      : '';
    return this.request<T>(endpoint + queryString, { method: 'GET' });
  }

  async post<T>(endpoint: string, data?: any, options?: RequestInit): Promise<T> {
    return this.request<T>(endpoint, {
      method: 'POST',
      body: data instanceof FormData ? data : (data ? JSON.stringify(data) : undefined),
      ...options,
    });
  }

  async put<T>(endpoint: string, data?: any): Promise<T> {
    return this.request<T>(endpoint, {
      method: 'PUT',
      body: data ? JSON.stringify(data) : undefined,
    });
  }

  async patch<T>(endpoint: string, data?: any): Promise<T> {
    return this.request<T>(endpoint, {
      method: 'PATCH',
      body: data ? JSON.stringify(data) : undefined,
    });
  }

  async delete<T>(endpoint: string): Promise<T> {
    return this.request<T>(endpoint, { method: 'DELETE' });
  }

  // Helper for paginated endpoints
  async getPaginated<T>(
    endpoint: string,
    page: number = 0,
    size: number = 20,
    params?: Record<string, any>
  ): Promise<PaginatedResponse<T>> {
    return this.get<PaginatedResponse<T>>(endpoint, {
      page,
      size,
      ...params,
    });
  }
}

// Singleton instance with validated config
export const apiService = new ApiService(envConfig.apiUrl);

export default apiService;

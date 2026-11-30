/**
 * Auth Types
 * Authentication and authorization types
 */

export type UserRole = 'CLIENT' | 'COLLECTOR' | 'ADMIN' | 'SECRETARIA';

export interface User {
  id: number;
  email: string;
  fullName: string;
  name?: string; // Alias for fullName
  role: UserRole;
  photoUrl?: string;
  createdAt: string;
}

export interface AuthState {
  user: User | null;
  token: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  error: string | null;
}

export interface MagicLinkToken {
  token: string;
  email: string;
  expiresAt: string;
}

// JWT Token payload structure
export interface JWTPayload {
  sub: string; // user ID
  email: string;
  role: UserRole;
  iat: number;
  exp: number;
}

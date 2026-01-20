/**
 * AuthContext - Authentication state management
 * Best Practice: Context + Reducer pattern for complex state
 * SRS v2.2: RF-07 (Magic Link authentication)
 */

'use client';

import React, { createContext, useReducer, useEffect, ReactNode } from 'react';
import { authService } from '@/lib/services/auth.service';
import type { AuthState, User } from '@/lib/types/auth.types';
import type { MagicLinkRequest } from '@/lib/types/api.types';

type AuthAction =
  | { type: 'AUTH_START' }
  | { type: 'AUTH_SUCCESS'; payload: { user: User; token: string } }
  | { type: 'AUTH_ERROR'; payload: string }
  | { type: 'LOGOUT' };

interface AuthContextType {
  state: AuthState;
  sendMagicLink: (email: string, userType: 'CLIENT' | 'COLLECTOR' | 'ADMIN') => Promise<void>;
  verifyMagicLink: (token: string) => Promise<void>;
  logout: () => Promise<void>;
  refreshAuth: () => Promise<void>;
}

const initialState: AuthState = {
  user: null,
  token: null,
  isAuthenticated: false,
  isLoading: true, // Start as loading to check existing session
  error: null,
};

function authReducer(state: AuthState, action: AuthAction): AuthState {
  switch (action.type) {
    case 'AUTH_START':
      return { ...state, isLoading: true, error: null };

    case 'AUTH_SUCCESS':
      return {
        user: action.payload.user,
        token: action.payload.token,
        isAuthenticated: true,
        isLoading: false,
        error: null,
      };

    case 'AUTH_ERROR':
      return {
        ...state,
        isAuthenticated: false,
        isLoading: false,
        error: action.payload,
      };

    case 'LOGOUT':
      return initialState;

    default:
      return state;
  }
}

export const AuthContext = createContext<AuthContextType | undefined>(undefined);

interface AuthProviderProps {
  children: ReactNode;
}

export function AuthProvider({ children }: AuthProviderProps) {
  const [state, dispatch] = useReducer(authReducer, initialState);

  // Check for existing session on mount
  useEffect(() => {
    const checkAuth = async () => {
      try {
        const token = authService.getToken();
        if (!token || authService.isTokenExpired(token)) {
          dispatch({ type: 'LOGOUT' });
          return;
        }

        const user = await authService.getCurrentUser();
        dispatch({
          type: 'AUTH_SUCCESS',
          payload: { user, token },
        });
      } catch (error) {
        dispatch({ type: 'LOGOUT' });
      }
    };

    checkAuth();
  }, []);

  const sendMagicLink = async (email: string, userType: 'CLIENT' | 'COLLECTOR' | 'ADMIN') => {
    dispatch({ type: 'AUTH_START' });

    try {
      const request: MagicLinkRequest = { email, userType };
      await authService.sendMagicLink(request);
      // Success - user should check their email
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Failed to send magic link';
      dispatch({ type: 'AUTH_ERROR', payload: message });
      throw error;
    }
  };

  const verifyMagicLink = async (token: string) => {
    dispatch({ type: 'AUTH_START' });

    try {
      const response = await authService.verifyMagicLink(token);
      dispatch({
        type: 'AUTH_SUCCESS',
        payload: {
          user: response.user,
          token: response.accessToken,
        },
      });
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Invalid or expired token';
      dispatch({ type: 'AUTH_ERROR', payload: message });
      throw error;
    }
  };

  const logout = async () => {
    try {
      await authService.logout();
    } finally {
      dispatch({ type: 'LOGOUT' });
    }
  };

  const refreshAuth = async () => {
    try {
      const response = await authService.refreshToken();
      dispatch({
        type: 'AUTH_SUCCESS',
        payload: {
          user: response.user,
          token: response.accessToken,
        },
      });
    } catch (error) {
      dispatch({ type: 'LOGOUT' });
      throw error;
    }
  };

  return (
    <AuthContext.Provider
      value={{
        state,
        sendMagicLink,
        verifyMagicLink,
        logout,
        refreshAuth,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export default AuthContext;

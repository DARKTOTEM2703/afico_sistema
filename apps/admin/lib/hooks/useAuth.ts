/**
 * useAuth Hook
 * Manages authentication state and operations
 * SRS v2.2: RF-07 (Magic Link)
 */

'use client';

import { useContext } from 'react';
import { AuthContext } from '@/lib/contexts/AuthContext';
import type { User, UserRole } from '@/lib/types/auth.types';

export function useAuth() {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }

  const { state, sendMagicLink, verifyMagicLink, logout, refreshAuth } = context;

  // Helper functions
  const hasRole = (role: UserRole): boolean => {
    return state.user?.role === role;
  };

  const isClient = () => hasRole('CLIENT');
  const isCollector = () => hasRole('COLLECTOR');
  const isAdmin = () => hasRole('ADMIN');
  const isSecretaria = () => hasRole('SECRETARIA');
  const isGerente = () => hasRole('GERENTE');
  const isOperador = () => hasRole('OPERADOR');
  const isCobrador = () => hasRole('COBRADOR');

  const canAccess = (requiredRole: UserRole): boolean => {
    if (!state.isAuthenticated) return false;

    // Admin can access everything
    if (state.user?.role === 'ADMIN') return true;

    return state.user?.role === requiredRole;
  };

  const hasAdminAccess = (): boolean => {
    return ['ADMIN', 'GERENTE', 'OPERADOR', 'COBRADOR'].includes(state.user?.role || '');
  };

  return {
    // State
    state, // Expose full state object
    user: state.user,
    token: state.token,
    isAuthenticated: state.isAuthenticated,
    isLoading: state.isLoading,
    error: state.error,

    // Actions
    sendMagicLink,
    verifyMagicLink,
    logout,
    refreshAuth,

    // Helper functions
    hasRole,
    isClient,
    isCollector,
    isAdmin,
    isSecretaria,
    canAccess,
  };
}

export default useAuth;

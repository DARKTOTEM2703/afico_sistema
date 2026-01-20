import type { HeadersInit } from 'node-fetch';

/**
 * Type-safe headers initialization
 * Prevents data leakage through implicit 'any' types
 */
export function createSecureHeaders(token?: string): Record<string, string> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
  };

  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  return headers;
}

/**
 * Sanitize error messages before logging/sending to client
 * SECURITY: Never expose internal errors or stack traces
 */
export function sanitizeErrorMessage(error: unknown): string {
  if (error instanceof Error) {
    // Only return safe error messages
    if (error.message.includes('Network') || error.message.includes('timeout')) {
      return 'Connection error. Please try again.';
    }
    if (error.message.includes('401') || error.message.includes('Unauthorized')) {
      return 'Authentication failed. Please login again.';
    }
    if (error.message.includes('403') || error.message.includes('Forbidden')) {
      return 'You do not have permission to perform this action.';
    }
    // Generic message for other errors
    return 'An error occurred. Please try again.';
  }

  return 'An unexpected error occurred.';
}

/**
 * Remove sensitive fields from objects before logging/sending
 */
export function redactSensitiveData(
  data: Record<string, any>,
  fieldsToRedact: string[] = ['token', 'password', 'secret', 'apiKey']
): Record<string, any> {
  const redacted = { ...data };

  fieldsToRedact.forEach((field) => {
    if (field in redacted) {
      redacted[field] = '[REDACTED]';
    }
  });

  return redacted;
}

/**
 * Validate email format without exposing regex details
 */
export function isValidEmail(email: string): boolean {
  const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  return emailRegex.test(email);
}

/**
 * Safely log errors without exposing sensitive information
 */
export function safeLog(
  level: 'info' | 'warn' | 'error',
  message: string,
  data?: Record<string, any>
): void {
  const redactedData = data ? redactSensitiveData(data) : undefined;

  if (typeof console !== 'undefined') {
    console[level === 'error' ? 'error' : level === 'warn' ? 'warn' : 'log'](
      message,
      redactedData
    );
  }
}

/**
 * Logger Service - Production-safe logging
 * Automatically disables console output in production
 * Supports different log levels and structured logging
 */

type LogLevel = 'debug' | 'info' | 'warn' | 'error';

interface LogContext {
    [key: string]: any;
}

class Logger {
    private isDevelopment: boolean;
    private isProduction: boolean;

    constructor() {
        this.isDevelopment = process.env.NODE_ENV === 'development';
        this.isProduction = process.env.NODE_ENV === 'production';
    }

    /**
     * Debug logs (only in development)
     */
    debug(message: string, context?: LogContext): void {
        if (this.isDevelopment) {
            console.log(`🔍 [DEBUG] ${message}`, context || '');
        }
    }

    /**
     * Info logs (development + staging)
     */
    info(message: string, context?: LogContext): void {
        if (!this.isProduction) {
            console.log(`ℹ️ [INFO] ${message}`, context || '');
        }
    }

    /**
     * Warning logs (all environments)
     */
    warn(message: string, context?: LogContext): void {
        console.warn(`⚠️ [WARN] ${message}`, context || '');
        // TODO: Send to monitoring service (Sentry, Datadog, etc.)
    }

    /**
     * Error logs (all environments)
     */
    error(message: string, error?: Error | unknown, context?: LogContext): void {
        console.error(`❌ [ERROR] ${message}`, {
            error: error instanceof Error ? {
                name: error.name,
                message: error.message,
                stack: this.isDevelopment ? error.stack : undefined,
            } : error,
            ...context,
        });

        // TODO: Send to error tracking service (Sentry)
        if (this.isProduction && typeof window !== 'undefined') {
            // window.Sentry?.captureException(error, { extra: context });
        }
    }

    /**
     * Security event logging (all environments, should go to SIEM)
     */
    security(event: string, context?: LogContext): void {
        const timestamp = new Date().toISOString();
        console.warn(`🔒 [SECURITY] ${timestamp} - ${event}`, context || '');

        // TODO: Send to security monitoring (SIEM)
        // Send to backend security log endpoint
    }

    /**
     * Performance logging (only in development)
     */
    performance(label: string, duration: number): void {
        if (this.isDevelopment) {
            console.log(`⚡ [PERF] ${label}: ${duration.toFixed(2)}ms`);
        }
    }

    /**
     * API request logging (only in development)
     */
    api(method: string, url: string, status: number, duration: number): void {
        if (this.isDevelopment) {
            const emoji = status >= 400 ? '❌' : status >= 300 ? '🔀' : '✅';
            console.log(`${emoji} [API] ${method} ${url} - ${status} (${duration}ms)`);
        }
    }

    /**
     * Measure performance of async operations
     */
    async measureAsync<T>(label: string, fn: () => Promise<T>): Promise<T> {
        const start = performance.now();
        try {
            const result = await fn();
            const duration = performance.now() - start;
            this.performance(label, duration);
            return result;
        } catch (error) {
            const duration = performance.now() - start;
            this.error(`${label} failed after ${duration.toFixed(2)}ms`, error);
            throw error;
        }
    }

    /**
     * Group related logs (only in development)
     */
    group(label: string, fn: () => void): void {
        if (this.isDevelopment) {
            console.group(label);
            fn();
            console.groupEnd();
        }
    }

    /**
     * Sanitize sensitive data before logging
     */
    private sanitize(data: any): any {
        if (typeof data !== 'object' || data === null) {
            return data;
        }

        const sensitiveKeys = ['password', 'token', 'secret', 'apiKey', 'authorization'];
        const sanitized = { ...data };

        for (const key in sanitized) {
            if (sensitiveKeys.some(sk => key.toLowerCase().includes(sk))) {
                sanitized[key] = '***REDACTED***';
            }
        }

        return sanitized;
    }

    /**
     * Log with automatic sanitization
     */
    logSafe(level: LogLevel, message: string, data?: any): void {
        const sanitized = this.sanitize(data);

        switch (level) {
            case 'debug':
                this.debug(message, sanitized);
                break;
            case 'info':
                this.info(message, sanitized);
                break;
            case 'warn':
                this.warn(message, sanitized);
                break;
            case 'error':
                this.error(message, undefined, sanitized);
                break;
        }
    }
}

// Singleton instance
export const logger = new Logger();

// Convenient exports
export default logger;

/**
 * Usage Examples:
 * 
 * import { logger } from '@/lib/services/logger.service';
 * 
 * // Basic logging
 * logger.debug('Component mounted');
 * logger.info('User logged in', { userId: 123 });
 * logger.warn('API response slow', { duration: 5000 });
 * logger.error('Failed to load data', error);
 * 
 * // Security events
 * logger.security('Unauthorized access attempt', { ip: '192.168.1.1' });
 * 
 * // Performance measurement
 * const data = await logger.measureAsync('fetch-users', () => fetchUsers());
 * 
 * // Group logs
 * logger.group('Payment Processing', () => {
 *   logger.info('Validating payment');
 *   logger.info('Processing transaction');
 *   logger.info('Sending confirmation');
 * });
 * 
 * // Safe logging (auto-sanitizes sensitive data)
 * logger.logSafe('info', 'Login attempt', { 
 *   username: 'user@example.com',
 *   password: '12345' // Will be redacted
 * });
 */

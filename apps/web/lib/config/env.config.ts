/**
 * Environment Configuration
 * Centralized environment variables with validation
 * Best Practice: Fail fast if required env vars are missing
 */

import { logger } from '@/lib/services/logger.service';

interface EnvConfig {
    apiUrl: string;
    wsUrl: string;
    gpsWsUrl: string;
    isDevelopment: boolean;
    isProduction: boolean;
    isTest: boolean;
}

function resolveEnv(value: string | undefined, key: string, fallback?: string): string {
    if (!value) {
        if (fallback !== undefined) {
            if (process.env.NODE_ENV === 'production') {
                logger.warn(`Missing env var ${key}, using fallback: ${fallback}`);
            }
            return fallback;
        }
        throw new Error(`Missing required environment variable: ${key}`);
    }

    return value;
}

function validateUrl(url: string, name: string): string {
    try {
        new URL(url);
        return url;
    } catch {
        throw new Error(`Invalid URL for ${name}: ${url}`);
    }
}

export const envConfig: EnvConfig = {
    apiUrl: validateUrl(
        resolveEnv(process.env.NEXT_PUBLIC_API_URL, 'NEXT_PUBLIC_API_URL', 'http://localhost:8888/afico-core/api/v1'),
        'API URL'
    ),
    wsUrl: validateUrl(
        resolveEnv(process.env.NEXT_PUBLIC_WS_URL, 'NEXT_PUBLIC_WS_URL', 'ws://localhost:8888/afico-core/ws'),
        'WebSocket URL'
    ),
    gpsWsUrl: validateUrl(
        resolveEnv(process.env.NEXT_PUBLIC_GPS_WS_URL, 'NEXT_PUBLIC_GPS_WS_URL', 'ws://localhost:8888/afico-core/ws-gps'),
        'GPS WebSocket URL'
    ),
    isDevelopment: process.env.NODE_ENV === 'development',
    isProduction: process.env.NODE_ENV === 'production',
    isTest: process.env.NODE_ENV === 'test',
};

// Log configuration in development
if (envConfig.isDevelopment) {
    logger.debug('Environment Configuration', {
        apiUrl: envConfig.apiUrl,
        wsUrl: envConfig.wsUrl,
        gpsWsUrl: envConfig.gpsWsUrl,
        env: process.env.NODE_ENV,
    });
}

export default envConfig;

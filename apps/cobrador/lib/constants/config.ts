/**
 * Application Constants
 * Best Practice: Centralized configuration values
 */

import envConfig from '@/lib/config/env.config';

export const APP_CONFIG = {
  NAME: 'Afico Sistema',
  VERSION: '2.2.0',
  DESCRIPTION: 'Plataforma Integral de Préstamos',
} as const;

export const API_CONFIG = {
  BASE_URL: envConfig.apiUrl,
  TIMEOUT: 30000, // 30 seconds
  RETRY_ATTEMPTS: 3,
} as const;

export const AUTH_CONFIG = {
  TOKEN_KEY: 'auth_token',
  USER_KEY: 'user',
  MAGIC_LINK_EXPIRY: 600, // 10 minutes in seconds
  SESSION_TIMEOUT: 3600000, // 1 hour in milliseconds
} as const;

export const STORAGE_KEYS = {
  AUTH_TOKEN: 'auth_token',
  USER: 'user',
  THEME: 'theme',
  LANGUAGE: 'language',
  OFFLINE_QUEUE: 'offline_queue',
} as const;

export const ROUTES = {
  // Public routes
  HOME: '/',
  LOGIN: '/login',
  MAGIC_LINK: '/magic-link',
  
  // Client routes
  CLIENT_DASHBOARD: '/cliente',
  CLIENT_LOANS: '/cliente/prestamos',
  CLIENT_PAYMENTS: '/cliente/pagos',
  CLIENT_PROFILE: '/cliente/perfil',
  
  // Admin routes
  ADMIN_DASHBOARD: '/admin',
  ADMIN_CLIENTS: '/admin/clientes',
  ADMIN_LOANS: '/admin/prestamos',
  ADMIN_PAYMENTS: '/admin/pagos',
  ADMIN_REPORTS: '/admin/reportes',
  ADMIN_SETTINGS: '/admin/configuracion',
  
  // Collector routes
  COLLECTOR_DASHBOARD: '/cobrador',
  COLLECTOR_ROUTE: '/cobrador/ruta',
  COLLECTOR_PAYMENTS: '/cobrador/pagos',
  COLLECTOR_HISTORY: '/cobrador/historial',
} as const;

export const PAGINATION = {
  DEFAULT_PAGE_SIZE: 20,
  PAGE_SIZE_OPTIONS: [10, 20, 50, 100],
} as const;

export const DATE_FORMATS = {
  DISPLAY: 'DD/MM/YYYY',
  API: 'YYYY-MM-DD',
  TIMESTAMP: 'YYYY-MM-DD HH:mm:ss',
} as const;

export const SYNC_CONFIG = {
  AUTO_SYNC_INTERVAL: 60000, // 1 minute
  MAX_RETRY_ATTEMPTS: 5,
  RETRY_DELAY: 5000, // 5 seconds
} as const;

export const GPS_CONFIG = {
  HIGH_ACCURACY: true,
  TIMEOUT: 10000, // 10 seconds
  MAXIMUM_AGE: 0,
  MIN_ACCURACY: 100, // meters
} as const;

/**
 * Offline Validators - Zod schemas for offline sync data
 * SRS v2.2: CE-03, CE-04 (Offline-first validation)
 */

import { z } from 'zod';

// Sync status enum
export const syncStatusSchema = z.enum(['PENDING', 'SYNCING', 'SUCCESS', 'ERROR']);

// Sync queue item schema
export const syncQueueItemSchema = z.object({
    id: z.string().uuid('Invalid sync item ID'),

    type: z.enum(['PAYMENT', 'CLIENT_UPDATE', 'LOAN_UPDATE', 'FILE_UPLOAD']),

    endpoint: z.string().min(1, 'Endpoint is required'),

    method: z.enum(['POST', 'PUT', 'PATCH', 'DELETE']),

    data: z.any(), // Payload data

    syncStatus: syncStatusSchema,

    createdAt: z.string().datetime(),

    lastAttempt: z.string().datetime().optional(),

    attemptCount: z.number().int().min(0).max(10),

    offlineId: z.string().optional(),

    priority: z.number().int().min(1).max(10).default(5),
});

// Offline payment schema
export const offlinePaymentSchema = z.object({
    temporaryId: z.string().uuid('Invalid temporary ID'),

    loanId: z.string().min(1, 'Loan ID is required'),

    amount: z.number().positive('Amount must be positive'),

    paymentDate: z.string().datetime(),

    paymentMethod: z.enum(['CASH', 'TRANSFER', 'CHECK']),

    reference: z.string().max(100, 'Reference cannot exceed 100 characters').optional(),

    notes: z.string().max(500, 'Notes cannot exceed 500 characters').optional(),

    gpsLatitude: z
        .number()
        .min(-90, 'Latitude must be between -90 and 90')
        .max(90, 'Latitude must be between -90 and 90')
        .optional(),

    gpsLongitude: z
        .number()
        .min(-180, 'Longitude must be between -180 and 180')
        .max(180, 'Longitude must be between -180 and 180')
        .optional(),

    gpsAccuracy: z.number().positive('GPS accuracy must be positive').optional(),

    collectorId: z.string().uuid('Invalid collector ID'),

    collectorName: z.string().min(2, 'Collector name is required'),

    syncStatus: syncStatusSchema,

    createdAt: z.string().datetime(),

    syncedAt: z.string().datetime().optional(),

    serverId: z.coerce.number().int().positive('Invalid server ID').optional(),
});

// Cached loan schema (for offline browsing)
export const cachedLoanSchema = z.object({
    id: z.coerce.number().int().positive('Invalid loan ID'),

    clientId: z.coerce.number().int().positive('Invalid client ID'),

    clientName: z.string().min(2, 'Client name is required'),

    amount: z.number().positive('Amount must be positive'),

    balance: z.number().min(0, 'Balance cannot be negative'),

    nextPaymentDate: z.string().datetime(),

    nextPaymentAmount: z.number().positive('Payment amount must be positive'),

    status: z.string().min(1, 'Status is required'),

    address: z.string().optional(),

    gpsLatitude: z.number().optional(),

    gpsLongitude: z.number().optional(),

    lastSyncedAt: z.string().datetime(),
});

// Cached client schema
export const cachedClientSchema = z.object({
    id: z.coerce.number().int().positive('Invalid client ID'),

    name: z.string().min(2, 'Name is required'),

    email: z.string().email('Invalid email').optional(),

    phone: z.string().regex(/^[\d\s\-\+\(\)]{10,20}$/, 'Invalid phone number'),

    address: z.string().optional(),

    documentType: z.string().min(1, 'Document type is required'),

    documentNumber: z.string().min(1, 'Document number is required'),

    gpsLatitude: z.number().optional(),

    gpsLongitude: z.number().optional(),

    lastSyncedAt: z.string().datetime(),
});

// Offline context schema
export const offlineContextSchema = z.object({
    isOnline: z.boolean(),

    pendingCount: z.number().int().min(0),

    isSyncing: z.boolean(),

    lastSyncAt: z.string().datetime().optional(),

    syncError: z.string().optional(),
});

// Sync progress event schema
export const syncProgressSchema = z.object({
    total: z.number().int().min(0),

    synced: z.number().int().min(0),

    failed: z.number().int().min(0),

    percentage: z.number().min(0).max(100),

    currentItem: z.string().optional(),
});

// Export types
export type SyncQueueItemData = z.infer<typeof syncQueueItemSchema>;
export type OfflinePaymentData = z.infer<typeof offlinePaymentSchema>;
export type CachedLoanData = z.infer<typeof cachedLoanSchema>;
export type CachedClientData = z.infer<typeof cachedClientSchema>;
export type OfflineContextData = z.infer<typeof offlineContextSchema>;
export type SyncProgressData = z.infer<typeof syncProgressSchema>;

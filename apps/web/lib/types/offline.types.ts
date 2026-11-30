/**
 * Offline Sync Types
 * CE-03, CE-04: Offline-first architecture for PWA
 */

export type SyncStatus = 'PENDING' | 'SYNCING' | 'SUCCESS' | 'ERROR' | 'SYNCED' | 'FAILED';

export interface OfflinePayment {
  temporaryId: string; // UUID
  loanId: number | string;
  installmentNumber?: number;
  amount: number;
  paymentDate: string;
  paymentMethod: string;
  reference?: string;
  gpsLatitude?: number;
  gpsLongitude?: number;
  gpsAccuracy?: number;
  notes?: string;
  collectorId?: string;
  collectorName?: string;
  createdAt: string; // when created offline
  syncStatus: SyncStatus;
  syncAttempts: number;
  lastSyncAttempt?: string;
  errorMessage?: string;
  syncedAt?: string;
  serverId?: string;
}

export interface SyncQueueItem {
  id: string; // UUID
  type: 'PAYMENT' | 'CLIENT_UPDATE' | 'LOAN_UPDATE' | 'FILE_UPLOAD';
  payload?: any;
  data?: any;
  endpoint?: string;
  method?: 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  createdAt: string;
  syncStatus: SyncStatus;
  attempts: number;
  attemptCount?: number;
  lastAttempt?: string;
  error?: string;
  offlineId?: string;
  priority?: 'LOW' | 'NORMAL' | 'HIGH' | number;
}

export interface SyncState {
  isOnline: boolean;
  isSyncing: boolean;
  pendingItems: number;
  lastSyncAt?: string;
  errors: string[];
}

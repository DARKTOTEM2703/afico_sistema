/**
 * Offline Sync Types
 * CE-03, CE-04: Offline-first architecture for PWA
 */

export type SyncStatus = 'PENDING' | 'SYNCING' | 'SUCCESS' | 'ERROR';

export interface OfflinePayment {
  temporaryId: string; // UUID
  loanId: number;
  installmentNumber: number;
  amount: number;
  paymentDate: string;
  paymentMethod: string;
  gpsLatitude?: number;
  gpsLongitude?: number;
  notes?: string;
  createdAt: string; // when created offline
  syncStatus: SyncStatus;
  syncAttempts: number;
  lastSyncAttempt?: string;
  errorMessage?: string;
}

export interface SyncQueueItem {
  id: string; // UUID
  type: 'PAYMENT' | 'CLIENT_UPDATE' | 'LOAN_UPDATE';
  payload: any;
  createdAt: string;
  syncStatus: SyncStatus;
  attempts: number;
  lastAttempt?: string;
  error?: string;
}

export interface SyncState {
  isOnline: boolean;
  isSyncing: boolean;
  pendingItems: number;
  lastSyncAt?: string;
  errors: string[];
}

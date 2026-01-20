/**
 * OfflineContext - Offline sync state management
 * SRS v2.2: CE-03 (Offline detection), CE-04 (Service Worker sync)
 * Best Practice: Offline-first PWA architecture
 */

'use client';

import React, { createContext, useReducer, useEffect, ReactNode, useCallback } from 'react';
import { offlineDb } from '@/lib/db/offline-db';
import { paymentService } from '@/lib/services/payment.service';
import type { SyncState, SyncQueueItem } from '@/lib/types/offline.types';

type OfflineAction =
  | { type: 'SET_ONLINE'; payload: boolean }
  | { type: 'SYNC_START' }
  | { type: 'SYNC_SUCCESS'; payload: { syncedCount: number } }
  | { type: 'SYNC_ERROR'; payload: string }
  | { type: 'UPDATE_PENDING_COUNT'; payload: number };

interface OfflineContextType {
  state: SyncState;
  queueItem: (item: Omit<SyncQueueItem, 'id' | 'createdAt' | 'syncStatus' | 'attempts'>) => Promise<void>;
  syncPending: () => Promise<void>;
  clearErrors: () => void;
}

const initialState: SyncState = {
  isOnline: typeof navigator !== 'undefined' ? navigator.onLine : true,
  isSyncing: false,
  pendingItems: 0,
  lastSyncAt: undefined,
  errors: [],
};

function offlineReducer(state: SyncState, action: OfflineAction): SyncState {
  switch (action.type) {
    case 'SET_ONLINE':
      return { ...state, isOnline: action.payload };

    case 'SYNC_START':
      return { ...state, isSyncing: true, errors: [] };

    case 'SYNC_SUCCESS':
      return {
        ...state,
        isSyncing: false,
        lastSyncAt: new Date().toISOString(),
        pendingItems: Math.max(0, state.pendingItems - action.payload.syncedCount),
      };

    case 'SYNC_ERROR':
      return {
        ...state,
        isSyncing: false,
        errors: [...state.errors, action.payload],
      };

    case 'UPDATE_PENDING_COUNT':
      return { ...state, pendingItems: action.payload };

    default:
      return state;
  }
}

export const OfflineContext = createContext<OfflineContextType | undefined>(undefined);

interface OfflineProviderProps {
  children: ReactNode;
}

export function OfflineProvider({ children }: OfflineProviderProps) {
  const [state, dispatch] = useReducer(offlineReducer, initialState);

  // Listen to online/offline events
  useEffect(() => {
    const handleOnline = () => {
      dispatch({ type: 'SET_ONLINE', payload: true });
      // Auto-sync when coming back online
      syncPending();
    };

    const handleOffline = () => {
      dispatch({ type: 'SET_ONLINE', payload: false });
    };

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);

    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  // Update pending count on mount and after syncs
  useEffect(() => {
    const updateCount = async () => {
      const count = await offlineDb.getPendingCount();
      dispatch({ type: 'UPDATE_PENDING_COUNT', payload: count });
    };
    updateCount();
  }, [state.lastSyncAt]);

  const queueItem = useCallback(async (
    item: Omit<SyncQueueItem, 'id' | 'createdAt' | 'syncStatus' | 'attempts'>
  ) => {
    const queueItem: SyncQueueItem = {
      ...item,
      id: crypto.randomUUID(),
      createdAt: new Date().toISOString(),
      syncStatus: 'PENDING',
      attempts: 0,
    };

    await offlineDb.addToQueue(queueItem);
    dispatch({ type: 'UPDATE_PENDING_COUNT', payload: state.pendingItems + 1 });
  }, [state.pendingItems]);

  const syncPending = useCallback(async () => {
    if (!state.isOnline || state.isSyncing) {
      return;
    }

    dispatch({ type: 'SYNC_START' });

    try {
      const pendingItems = await offlineDb.getPendingItems();
      
      if (pendingItems.length === 0) {
        dispatch({ type: 'SYNC_SUCCESS', payload: { syncedCount: 0 } });
        return;
      }

      // Process payments
      const payments = pendingItems
        .filter(item => item.type === 'PAYMENT')
        .map(item => item.payload);

      if (payments.length > 0) {
        const result = await paymentService.syncOfflinePayments(payments);
        
        // Remove successful items from queue
        for (const item of pendingItems) {
          if (item.type === 'PAYMENT' && 
              !result.failed.find(f => f.payment.temporaryId === item.payload.temporaryId)) {
            await offlineDb.removeFromQueue(item.id);
          } else {
            // Update failed items
            await offlineDb.updateQueueItem(item.id, {
              syncStatus: 'ERROR',
              attempts: item.attempts + 1,
              lastAttempt: new Date().toISOString(),
              error: result.failed.find(f => f.payment.temporaryId === item.payload.temporaryId)?.error,
            });
          }
        }

        dispatch({
          type: 'SYNC_SUCCESS',
          payload: { syncedCount: result.successful },
        });
      }
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Sync failed';
      dispatch({ type: 'SYNC_ERROR', payload: message });
    }
  }, [state.isOnline, state.isSyncing]);

  const clearErrors = useCallback(() => {
    dispatch({ type: 'SYNC_SUCCESS', payload: { syncedCount: 0 } });
  }, []);

  return (
    <OfflineContext.Provider
      value={{
        state,
        queueItem,
        syncPending,
        clearErrors,
      }}
    >
      {children}
    </OfflineContext.Provider>
  );
}

export default OfflineContext;

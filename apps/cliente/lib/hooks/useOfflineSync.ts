/**
 * useOfflineSync Hook
 * Manages offline data synchronization
 * SRS v2.2: CE-03 (Offline detection), CE-04 (Service Worker sync)
 */

'use client';

import { useContext } from 'react';
import { OfflineContext } from '@/lib/contexts/OfflineContext';

export function useOfflineSync() {
  const context = useContext(OfflineContext);

  if (!context) {
    throw new Error('useOfflineSync must be used within an OfflineProvider');
  }

  return context;
}

// Hook to check online status
export function useOnlineStatus() {
  const { state } = useOfflineSync();
  return state.isOnline;
}

// Hook to queue offline actions
export function useOfflineQueue() {
  const { queueItem, syncPending } = useOfflineSync();
  return {
    queueItem,
    syncPending,
  };
}

export default useOfflineSync;

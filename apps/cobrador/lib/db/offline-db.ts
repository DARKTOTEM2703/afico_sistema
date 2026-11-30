/**
 * IndexedDB Schema and Operations
 * SRS v2.2: CE-03, CE-04 (Offline-first architecture)
 * Best Practice: Structured offline storage for PWA
 */

import type { SyncQueueItem, OfflinePayment } from '@/lib/types/offline.types';

const DB_NAME = 'afico_offline_db';
const DB_VERSION = 1;

export const STORES = {
  SYNC_QUEUE: 'syncQueue',
  OFFLINE_PAYMENTS: 'offlinePayments',
  CACHED_LOANS: 'cachedLoans',
  CACHED_CLIENTS: 'cachedClients',
} as const;

class OfflineDB {
  private db: IDBDatabase | null = null;

  async init(): Promise<void> {
    return new Promise((resolve, reject) => {
      const request = indexedDB.open(DB_NAME, DB_VERSION);

      request.onerror = () => reject(request.error);
      request.onsuccess = () => {
        this.db = request.result;
        resolve();
      };

      request.onupgradeneeded = (event) => {
        const db = (event.target as IDBOpenDBRequest).result;

        // Sync Queue Store
        if (!db.objectStoreNames.contains(STORES.SYNC_QUEUE)) {
          const syncStore = db.createObjectStore(STORES.SYNC_QUEUE, { keyPath: 'id' });
          syncStore.createIndex('syncStatus', 'syncStatus');
          syncStore.createIndex('createdAt', 'createdAt');
          syncStore.createIndex('type', 'type');
        }

        // Offline Payments Store
        if (!db.objectStoreNames.contains(STORES.OFFLINE_PAYMENTS)) {
          const paymentsStore = db.createObjectStore(STORES.OFFLINE_PAYMENTS, {
            keyPath: 'temporaryId',
          });
          paymentsStore.createIndex('loanId', 'loanId');
          paymentsStore.createIndex('syncStatus', 'syncStatus');
          paymentsStore.createIndex('createdAt', 'createdAt');
        }

        // Cached Loans Store
        if (!db.objectStoreNames.contains(STORES.CACHED_LOANS)) {
          const loansStore = db.createObjectStore(STORES.CACHED_LOANS, { keyPath: 'id' });
          loansStore.createIndex('clientId', 'clientId');
          loansStore.createIndex('status', 'status');
        }

        // Cached Clients Store
        if (!db.objectStoreNames.contains(STORES.CACHED_CLIENTS)) {
          db.createObjectStore(STORES.CACHED_CLIENTS, { keyPath: 'id' });
        }
      };
    });
  }

  private async getStore(storeName: string, mode: IDBTransactionMode = 'readonly'): Promise<IDBObjectStore> {
    if (!this.db) await this.init();
    if (!this.db) throw new Error('Database not initialized');

    const transaction = this.db.transaction(storeName, mode);
    return transaction.objectStore(storeName);
  }

  // ============================================================================
  // SYNC QUEUE OPERATIONS
  // ============================================================================

  async addToQueue(item: SyncQueueItem): Promise<void> {
    const store = await this.getStore(STORES.SYNC_QUEUE, 'readwrite');
    await new Promise((resolve, reject) => {
      const request = store.add(item);
      request.onsuccess = () => resolve(undefined);
      request.onerror = () => reject(request.error);
    });
  }

  async getPendingItems(): Promise<SyncQueueItem[]> {
    const store = await this.getStore(STORES.SYNC_QUEUE);
    const index = store.index('syncStatus');

    return new Promise((resolve, reject) => {
      const request = index.getAll('PENDING');
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
  }

  async getPendingCount(): Promise<number> {
    const store = await this.getStore(STORES.SYNC_QUEUE);
    const index = store.index('syncStatus');

    return new Promise((resolve, reject) => {
      const request = index.count('PENDING');
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
  }

  async updateQueueItem(
    id: string,
    updates: Partial<SyncQueueItem>
  ): Promise<void> {
    const store = await this.getStore(STORES.SYNC_QUEUE, 'readwrite');

    return new Promise((resolve, reject) => {
      const getRequest = store.get(id);

      getRequest.onsuccess = () => {
        const item = getRequest.result;
        if (!item) {
          reject(new Error('Item not found'));
          return;
        }

        const updatedItem = { ...item, ...updates };
        const putRequest = store.put(updatedItem);

        putRequest.onsuccess = () => resolve(undefined);
        putRequest.onerror = () => reject(putRequest.error);
      };

      getRequest.onerror = () => reject(getRequest.error);
    });
  }

  async removeFromQueue(id: string): Promise<void> {
    const store = await this.getStore(STORES.SYNC_QUEUE, 'readwrite');

    return new Promise((resolve, reject) => {
      const request = store.delete(id);
      request.onsuccess = () => resolve(undefined);
      request.onerror = () => reject(request.error);
    });
  }

  async updateItemStatus(id: string, status: SyncQueueItem['syncStatus']): Promise<void> {
    return this.updateQueueItem(id, { syncStatus: status });
  }

  async deleteFromQueue(id: string): Promise<void> {
    return this.removeFromQueue(id);
  }

  async getFailedItems(): Promise<SyncQueueItem[]> {
    const store = await this.getStore(STORES.SYNC_QUEUE);
    const index = store.index('syncStatus');

    return new Promise((resolve, reject) => {
      const request = index.getAll('ERROR');
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
  }

  async clearSyncedItems(): Promise<void> {
    const store = await this.getStore(STORES.SYNC_QUEUE, 'readwrite');
    const index = store.index('syncStatus');

    return new Promise((resolve, reject) => {
      const request = index.openCursor('SUCCESS');
      
      request.onsuccess = (event) => {
        const cursor = (event.target as IDBRequest).result;
        if (cursor) {
          cursor.delete();
          cursor.continue();
        } else {
          resolve();
        }
      };

      request.onerror = () => reject(request.error);
    });
  }

  async updateOfflinePayment(
    temporaryId: string,
    updates: Partial<OfflinePayment>
  ): Promise<void> {
    const store = await this.getStore(STORES.OFFLINE_PAYMENTS, 'readwrite');

    return new Promise((resolve, reject) => {
      const getRequest = store.get(temporaryId);

      getRequest.onsuccess = () => {
        const payment = getRequest.result;
        if (!payment) {
          reject(new Error('Payment not found'));
          return;
        }

        const updatedPayment = { ...payment, ...updates };
        const putRequest = store.put(updatedPayment);

        putRequest.onsuccess = () => resolve(undefined);
        putRequest.onerror = () => reject(putRequest.error);
      };

      getRequest.onerror = () => reject(getRequest.error);
    });
  }

  // ============================================================================
  // OFFLINE PAYMENTS OPERATIONS
  // ============================================================================

  async saveOfflinePayment(payment: OfflinePayment): Promise<void> {
    const store = await this.getStore(STORES.OFFLINE_PAYMENTS, 'readwrite');

    return new Promise((resolve, reject) => {
      const request = store.add(payment);
      request.onsuccess = () => resolve(undefined);
      request.onerror = () => reject(request.error);
    });
  }

  async getOfflinePayments(): Promise<OfflinePayment[]> {
    const store = await this.getStore(STORES.OFFLINE_PAYMENTS);

    return new Promise((resolve, reject) => {
      const request = store.getAll();
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
  }

  async deleteOfflinePayment(temporaryId: string): Promise<void> {
    const store = await this.getStore(STORES.OFFLINE_PAYMENTS, 'readwrite');

    return new Promise((resolve, reject) => {
      const request = store.delete(temporaryId);
      request.onsuccess = () => resolve(undefined);
      request.onerror = () => reject(request.error);
    });
  }

  // ============================================================================
  // CACHE OPERATIONS (for offline browsing)
  // ============================================================================

  async cacheLoans(loans: any[]): Promise<void> {
    const store = await this.getStore(STORES.CACHED_LOANS, 'readwrite');

    for (const loan of loans) {
      await new Promise((resolve, reject) => {
        const request = store.put(loan);
        request.onsuccess = () => resolve(undefined);
        request.onerror = () => reject(request.error);
      });
    }
  }

  async getCachedLoans(): Promise<any[]> {
    const store = await this.getStore(STORES.CACHED_LOANS);

    return new Promise((resolve, reject) => {
      const request = store.getAll();
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
  }

  async clearAllData(): Promise<void> {
    if (!this.db) return;

    const storeNames = Object.values(STORES);

    for (const storeName of storeNames) {
      const store = await this.getStore(storeName, 'readwrite');
      await new Promise((resolve, reject) => {
        const request = store.clear();
        request.onsuccess = () => resolve(undefined);
        request.onerror = () => reject(request.error);
      });
    }
  }
}

export const offlineDB = new OfflineDB();

// Initialize DB on import
if (typeof window !== 'undefined') {
  offlineDB.init().catch(console.error);
}

export default offlineDB;

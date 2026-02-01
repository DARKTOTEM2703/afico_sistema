/**
 * Offline Sync Service - Background synchronization
 * SRS v2.2: CE-03, CE-04 (Offline-first with background sync)
 * Best Practice: Service Worker integration + IndexedDB
 */

import { offlineDB } from '@/lib/db/offline-db';
import apiService from './api.service';
import type { SyncQueueItem, SyncStatus } from '@/lib/types/offline.types';

export interface SyncResult {
    success: boolean;
    syncedItems: number;
    failedItems: number;
    errors: Array<{ itemId: string; error: string }>;
}

export interface SyncProgress {
    total: number;
    synced: number;
    failed: number;
    percentage: number;
}

class OfflineSyncService {
    private syncInProgress = false;
    private syncInterval: NodeJS.Timeout | null = null;
    private listeners: Array<(progress: SyncProgress) => void> = [];

    /**
     * Start automatic background sync
     * Syncs every 30 seconds when online
     */
    startAutoSync(intervalMs: number = 30000): void {
        if (this.syncInterval) {
            this.stopAutoSync();
        }

        this.syncInterval = setInterval(() => {
            if (this.isOnline() && !this.syncInProgress) {
                this.syncPendingItems();
            }
        }, intervalMs);

        // Also sync on network status change
        if (typeof window !== 'undefined') {
            window.addEventListener('online', () => this.syncPendingItems());
        }
    }

    /**
     * Stop automatic sync
     */
    stopAutoSync(): void {
        if (this.syncInterval) {
            clearInterval(this.syncInterval);
            this.syncInterval = null;
        }
    }

    /**
     * Manually trigger sync
     */
    async syncPendingItems(): Promise<SyncResult> {
        if (this.syncInProgress) {
            throw new Error('Sync already in progress');
        }

        if (!this.isOnline()) {
            throw new Error('Cannot sync while offline');
        }

        this.syncInProgress = true;

        const result: SyncResult = {
            success: true,
            syncedItems: 0,
            failedItems: 0,
            errors: [],
        };

        try {
            const pendingItems = await offlineDB.getPendingItems();
            const total = pendingItems.length;

            for (let i = 0; i < pendingItems.length; i++) {
                const item = pendingItems[i];

                try {
                    await this.syncItem(item);
                    result.syncedItems++;

                    // Notify progress
                    this.notifyProgress({
                        total,
                        synced: result.syncedItems,
                        failed: result.failedItems,
                        percentage: ((result.syncedItems + result.failedItems) / total) * 100,
                    });
                } catch (error) {
                    result.failedItems++;
                    result.errors.push({
                        itemId: item.id,
                        error: error instanceof Error ? error.message : 'Unknown error',
                    });

                    // Update item status to ERROR
                    await offlineDB.updateItemStatus(item.id, 'ERROR');
                }
            }

            result.success = result.failedItems === 0;
        } finally {
            this.syncInProgress = false;
        }

        return result;
    }

    /**
     * Sync a single item
     */
    private async syncItem(item: SyncQueueItem): Promise<void> {
        // Update status to SYNCING
        await offlineDB.updateItemStatus(item.id, 'SYNCING');

        switch (item.type) {
            case 'PAYMENT':
                await this.syncPayment(item);
                break;
            case 'LOAN_UPDATE':
                await this.syncLoanUpdate(item);
                break;
            case 'CLIENT_UPDATE':
                await this.syncClientUpdate(item);
                break;
            case 'FILE_UPLOAD':
                await this.syncFileUpload(item);
                break;
            default:
                throw new Error(`Unknown sync type: ${item.type}`);
        }

        // Mark as synced
        await offlineDB.updateItemStatus(item.id, 'SUCCESS');
        await offlineDB.deleteFromQueue(item.id);
    }

    /**
     * Sync offline payment to backend
     */
    private async syncPayment(item: SyncQueueItem): Promise<void> {
        // Prefer data over payload (data is the new standard)
        if (!item.data && !item.payload) {
            throw new Error('Payment sync item missing data');
        }

        const paymentData = item.data ?? item.payload;
        const response = await apiService.post<{ id: string }>('/payments', paymentData);

        // Update offline payment with server ID
        if (!item.offlineId) {
            console.warn('Payment synced but no offlineId to update local record');
            return;
        }

        await offlineDB.updateOfflinePayment(item.offlineId, {
            syncStatus: 'SUCCESS',
            serverId: response.id,
            syncedAt: new Date().toISOString(),
        });
    }

    /**
     * Sync loan update
     */
    private async syncLoanUpdate(item: SyncQueueItem): Promise<void> {
        if (!item.data && !item.payload) {
            throw new Error('Loan update sync item missing data');
        }

        const loanData = item.data ?? item.payload;

        if (!loanData.id) {
            throw new Error('Loan update missing required field: id');
        }

        await apiService.put(`/loans/${loanData.id}`, loanData);
    }

    /**
     * Sync client update
     */
    private async syncClientUpdate(item: SyncQueueItem): Promise<void> {
        if (!item.data && !item.payload) {
            throw new Error('Client update sync item missing data');
        }

        const clientData = item.data ?? item.payload;

        if (!clientData.id) {
            throw new Error('Client update missing required field: id');
        }

        await apiService.put(`/clients/${clientData.id}`, clientData);
    }

    /**
     * Sync file upload
     */
    private async syncFileUpload(item: SyncQueueItem): Promise<void> {
        if (!item.data && !item.payload) {
            throw new Error('File upload sync item missing data');
        }

        const fileData = item.data ?? item.payload;

        if (!fileData.file) {
            throw new Error('File upload missing required field: file');
        }

        // File uploads require special handling
        const formData = new FormData();
        formData.append('file', fileData.file);

        if (fileData.metadata) {
            formData.append('metadata', JSON.stringify(fileData.metadata));
        }

        await apiService.post('/storage/upload', formData);
    }

    /**
     * Get pending items count
     */
    async getPendingCount(): Promise<number> {
        return offlineDB.getPendingCount();
    }

    /**
     * Get sync status
     */
    isSyncing(): boolean {
        return this.syncInProgress;
    }

    /**
     * Check if online
     */
    isOnline(): boolean {
        if (typeof navigator === 'undefined') return true;
        return navigator.onLine;
    }

    /**
     * Subscribe to sync progress
     */
    onProgress(callback: (progress: SyncProgress) => void): () => void {
        this.listeners.push(callback);

        // Return unsubscribe function
        return () => {
            const index = this.listeners.indexOf(callback);
            if (index > -1) {
                this.listeners.splice(index, 1);
            }
        };
    }

    /**
     * Notify all listeners of progress
     */
    private notifyProgress(progress: SyncProgress): void {
        this.listeners.forEach((listener) => listener(progress));
    }

    /**
     * Force sync all offline data (manual intervention)
     */
    async forceSyncAll(): Promise<SyncResult> {
        return this.syncPendingItems();
    }

    /**
     * Clear all synced items from queue
     */
    async clearSyncedItems(): Promise<void> {
        await offlineDB.clearSyncedItems();
    }

    /**
     * Retry failed items
     */
    async retryFailedItems(): Promise<SyncResult> {
        const failedItems = await offlineDB.getFailedItems();

        // Reset failed items to PENDING
        for (const item of failedItems) {
            await offlineDB.updateItemStatus(item.id, 'PENDING');
        }

        return this.syncPendingItems();
    }

    /**
     * Register service worker for background sync
     */
    async registerServiceWorker(): Promise<ServiceWorkerRegistration | null> {
        if (typeof navigator === 'undefined' || !('serviceWorker' in navigator)) {
            console.warn('Service Worker not supported');
            return null;
        }

        try {
            const registration = await navigator.serviceWorker.register('/service-worker.js');
            console.log('Service Worker registered:', registration);

            // Register background sync if supported
            if ('sync' in registration) {
                await (registration as any).sync.register('sync-offline-data');
                console.log('Background sync registered');
            }

            return registration;
        } catch (error) {
            console.error('Service Worker registration failed:', error);
            return null;
        }
    }

    /**
     * Check if service worker is active
     */
    hasServiceWorker(): boolean {
        if (typeof navigator === 'undefined') return false;
        return 'serviceWorker' in navigator && navigator.serviceWorker.controller !== null;
    }
}

export const offlineSyncService = new OfflineSyncService();
export default offlineSyncService;

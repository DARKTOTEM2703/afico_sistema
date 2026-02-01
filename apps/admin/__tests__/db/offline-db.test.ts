/**
 * Offline DB Tests
 * SRS v2.2: CE-03, CE-04 (Offline-first IndexedDB)
 */

import { offlineDB, STORES } from '@/lib/db/offline-db';
import type { SyncQueueItem, OfflinePayment } from '@/lib/types/offline.types';

describe('OfflineDB', () => {
    beforeEach(async () => {
        // Clear all data before each test
        await offlineDB.init();
        await offlineDB.clearAllData();
    });

    describe('Sync Queue Operations', () => {
        it('should add item to sync queue', async () => {
            const item: SyncQueueItem = {
                id: 'test-123',
                type: 'PAYMENT',
                endpoint: '/payments',
                method: 'POST',
                data: { amount: 100 },
                syncStatus: 'PENDING',
                createdAt: new Date().toISOString(),
                attempts: 0,
            };

            await offlineDB.addToQueue(item);

            const pending = await offlineDB.getPendingItems();
            expect(pending).toHaveLength(1);
            expect(pending[0].id).toBe('test-123');
        });

        it('should get pending items count', async () => {
            const items: SyncQueueItem[] = [
                {
                    id: 'test-1',
                    type: 'PAYMENT',
                    endpoint: '/payments',
                    method: 'POST',
                    data: {},
                    syncStatus: 'PENDING',
                    createdAt: new Date().toISOString(),
                    attempts: 0,
                },
                {
                    id: 'test-2',
                    type: 'PAYMENT',
                    endpoint: '/payments',
                    method: 'POST',
                    data: {},
                    syncStatus: 'PENDING',
                    createdAt: new Date().toISOString(),
                    attempts: 0,
                },
            ];

            for (const item of items) {
                await offlineDB.addToQueue(item);
            }

            const count = await offlineDB.getPendingCount();
            expect(count).toBe(2);
        });

        it('should update item status', async () => {
            const item: SyncQueueItem = {
                id: 'test-123',
                type: 'PAYMENT',
                endpoint: '/payments',
                method: 'POST',
                data: {},
                syncStatus: 'PENDING',
                createdAt: new Date().toISOString(),
                attempts: 0,
            };

            await offlineDB.addToQueue(item);
            await offlineDB.updateItemStatus('test-123', 'SUCCESS');

            const pending = await offlineDB.getPendingItems();
            expect(pending).toHaveLength(0);
        });

        it('should delete item from queue', async () => {
            const item: SyncQueueItem = {
                id: 'test-123',
                type: 'PAYMENT',
                endpoint: '/payments',
                method: 'POST',
                data: {},
                syncStatus: 'PENDING',
                createdAt: new Date().toISOString(),
                attempts: 0,
            };

            await offlineDB.addToQueue(item);
            await offlineDB.deleteFromQueue('test-123');

            const pending = await offlineDB.getPendingItems();
            expect(pending).toHaveLength(0);
        });
    });

    describe('Offline Payments Operations', () => {
        it('should save offline payment', async () => {
            const payment: OfflinePayment = {
                temporaryId: 'temp-123',
                loanId: 1,
                installmentNumber: 1,
                amount: 500,
                paymentDate: new Date().toISOString(),
                paymentMethod: 'CASH',
                gpsLatitude: -34.397,
                gpsLongitude: 150.644,
                createdAt: new Date().toISOString(),
                syncStatus: 'PENDING',
                syncAttempts: 0,
            };

            await offlineDB.saveOfflinePayment(payment);

            const payments = await offlineDB.getOfflinePayments();
            expect(payments).toHaveLength(1);
            expect(payments[0].temporaryId).toBe('temp-123');
        });

        it('should update offline payment', async () => {
            const payment: OfflinePayment = {
                temporaryId: 'temp-123',
                loanId: 1,
                installmentNumber: 1,
                amount: 500,
                paymentDate: new Date().toISOString(),
                paymentMethod: 'CASH',
                createdAt: new Date().toISOString(),
                syncStatus: 'PENDING',
                syncAttempts: 0,
            };

            await offlineDB.saveOfflinePayment(payment);
            await offlineDB.updateOfflinePayment('temp-123', {
                syncStatus: 'SUCCESS',
            });

            const payments = await offlineDB.getOfflinePayments();
            expect(payments[0].syncStatus).toBe('SUCCESS');
        });

        it('should delete offline payment', async () => {
            const payment: OfflinePayment = {
                temporaryId: 'temp-123',
                loanId: 1,
                installmentNumber: 1,
                amount: 500,
                paymentDate: new Date().toISOString(),
                paymentMethod: 'CASH',
                createdAt: new Date().toISOString(),
                syncStatus: 'PENDING',
                syncAttempts: 0,
            };

            await offlineDB.saveOfflinePayment(payment);
            await offlineDB.deleteOfflinePayment('temp-123');

            const payments = await offlineDB.getOfflinePayments();
            expect(payments).toHaveLength(0);
        });
    });

    describe('Cache Operations', () => {
        it('should cache loans', async () => {
            const loans = [
                { id: 'loan-1', clientId: 'client-1', amount: 1000, status: 'ACTIVE' },
                { id: 'loan-2', clientId: 'client-2', amount: 2000, status: 'ACTIVE' },
            ];

            await offlineDB.cacheLoans(loans);

            const cached = await offlineDB.getCachedLoans();
            expect(cached).toHaveLength(2);
            expect(cached[0].id).toBe('loan-1');
        });

        it('should clear all data', async () => {
            const item: SyncQueueItem = {
                id: 'test-123',
                type: 'PAYMENT',
                endpoint: '/payments',
                method: 'POST',
                data: {},
                syncStatus: 'PENDING',
                createdAt: new Date().toISOString(),
                attempts: 0,
            };

            await offlineDB.addToQueue(item);
            await offlineDB.clearAllData();

            const pending = await offlineDB.getPendingItems();
            expect(pending).toHaveLength(0);
        });
    });
});

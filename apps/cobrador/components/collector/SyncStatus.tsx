/**
 * Sync Status Component - Show offline sync status
 * SRS v2.2: CE-03, CE-04 (Background synchronization indicator)
 */

'use client';

import { useEffect, useState } from 'react';
import { Button } from '@/components/ui/button';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Loader2, RefreshCw, CheckCircle2, WifiOff, AlertCircle } from 'lucide-react';
import { offlineSyncService } from '@/lib/services/offline-sync.service';
import { offlineDB } from '@/lib/db/offline-db';
import type { SyncProgress } from '@/lib/services/offline-sync.service';

export function SyncStatus() {
    const [isOnline, setIsOnline] = useState(typeof navigator !== 'undefined' && navigator.onLine);
    const [isSyncing, setIsSyncing] = useState(false);
    const [pendingCount, setPendingCount] = useState(0);
    const [syncProgress, setSyncProgress] = useState<SyncProgress | null>(null);
    const [lastSyncError, setLastSyncError] = useState<string | null>(null);

    // Update pending count
    const updatePendingCount = async () => {
        try {
            const count = await offlineDB.getPendingCount();
            setPendingCount(count);
        } catch (error) {
            console.error('Failed to get pending count:', error);
        }
    };

    // Monitor online status
    useEffect(() => {
        const handleOnline = () => {
            setIsOnline(true);
            // Auto-sync when coming online
            if (pendingCount > 0) {
                handleSync();
            }
        };

        const handleOffline = () => setIsOnline(false);

        window.addEventListener('online', handleOnline);
        window.addEventListener('offline', handleOffline);

        return () => {
            window.removeEventListener('online', handleOnline);
            window.removeEventListener('offline', handleOffline);
        };
    }, [pendingCount]);

    // Initial load
    useEffect(() => {
        updatePendingCount();

        // Update every 10 seconds
        const interval = setInterval(updatePendingCount, 10000);
        return () => clearInterval(interval);
    }, []);

    // Subscribe to sync progress
    useEffect(() => {
        const unsubscribe = offlineSyncService.onProgress((progress) => {
            setSyncProgress(progress);
            setIsSyncing(true);

            // Update when sync completes
            if (progress.percentage === 100) {
                setTimeout(() => {
                    setIsSyncing(false);
                    setSyncProgress(null);
                    updatePendingCount();
                }, 1000);
            }
        });

        return unsubscribe;
    }, []);

    // Manual sync
    const handleSync = async () => {
        if (!isOnline) {
            setLastSyncError('No hay conexión a internet');
            return;
        }

        setIsSyncing(true);
        setLastSyncError(null);

        try {
            const result = await offlineSyncService.syncPendingItems();

            if (!result.success && result.errors.length > 0) {
                setLastSyncError(`${result.failedItems} elementos fallaron`);
            }

            await updatePendingCount();
        } catch (error) {
            setLastSyncError(error instanceof Error ? error.message : 'Error al sincronizar');
        } finally {
            setIsSyncing(false);
            setSyncProgress(null);
        }
    };

    // Don't show if no pending items and online
    if (pendingCount === 0 && isOnline && !isSyncing) {
        return null;
    }

    return (
        <div className="fixed bottom-4 right-4 z-50 max-w-sm">
            <Alert className="shadow-lg">
                <div className="flex items-start gap-3">
                    {isSyncing ? (
                        <Loader2 className="h-5 w-5 animate-spin text-primary flex-shrink-0 mt-0.5" />
                    ) : !isOnline ? (
                        <WifiOff className="h-5 w-5 text-amber-500 flex-shrink-0 mt-0.5" />
                    ) : lastSyncError ? (
                        <AlertCircle className="h-5 w-5 text-destructive flex-shrink-0 mt-0.5" />
                    ) : (
                        <CheckCircle2 className="h-5 w-5 text-green-500 flex-shrink-0 mt-0.5" />
                    )}

                    <div className="flex-1 space-y-2">
                        <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold text-sm">
                                {isSyncing
                                    ? 'Sincronizando...'
                                    : !isOnline
                                        ? 'Modo sin conexión'
                                        : lastSyncError
                                            ? 'Error de sincronización'
                                            : 'Sincronizado'}
                            </span>

                            {pendingCount > 0 && (
                                <Badge variant="secondary" className="text-xs">
                                    {pendingCount} pendientes
                                </Badge>
                            )}
                        </div>

                        <AlertDescription className="text-xs">
                            {isSyncing && syncProgress ? (
                                <>
                                    Progreso: {syncProgress.synced}/{syncProgress.total}
                                    {syncProgress.failed > 0 && ` (${syncProgress.failed} errores)`}
                                </>
                            ) : !isOnline ? (
                                <>
                                    {pendingCount > 0
                                        ? `${pendingCount} pagos se sincronizarán cuando haya conexión`
                                        : 'Sin conexión a internet'}
                                </>
                            ) : lastSyncError ? (
                                lastSyncError
                            ) : (
                                'Todos los datos sincronizados'
                            )}
                        </AlertDescription>

                        {/* Progress bar */}
                        {isSyncing && syncProgress && (
                            <div className="w-full bg-secondary rounded-full h-1.5">
                                <div
                                    className="bg-primary h-1.5 rounded-full transition-all duration-300"
                                    style={{ width: `${syncProgress.percentage}%` }}
                                />
                            </div>
                        )}

                        {/* Actions */}
                        {pendingCount > 0 && !isSyncing && isOnline && (
                            <Button
                                size="sm"
                                variant="outline"
                                className="w-full text-xs h-7"
                                onClick={handleSync}
                            >
                                <RefreshCw className="h-3 w-3 mr-1" />
                                Sincronizar ahora
                            </Button>
                        )}
                    </div>
                </div>
            </Alert>
        </div>
    );
}

export default SyncStatus;

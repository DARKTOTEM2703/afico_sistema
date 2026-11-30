/**
 * Service Worker - Progressive Web App
 * SRS v2.2: RNF-01 (PWA offline-first)
 * Features: Offline caching, background sync, push notifications
 */

const CACHE_NAME = 'afico-v1';
const CACHE_URLS = [
    '/',
    '/offline',
    '/manifest.json',
    '/favicon.ico',
];

// Install event - cache resources
self.addEventListener('install', (event) => {
    console.log('[SW] Installing...');

    event.waitUntil(
        caches.open(CACHE_NAME).then((cache) => {
            console.log('[SW] Caching app shell');
            return cache.addAll(CACHE_URLS);
        })
    );

    // Force activation
    self.skipWaiting();
});

// Activate event - clean old caches
self.addEventListener('activate', (event) => {
    console.log('[SW] Activating...');

    event.waitUntil(
        caches.keys().then((cacheNames) => {
            return Promise.all(
                cacheNames.map((cacheName) => {
                    if (cacheName !== CACHE_NAME) {
                        console.log('[SW] Deleting old cache:', cacheName);
                        return caches.delete(cacheName);
                    }
                })
            );
        })
    );

    // Take control immediately
    return self.clients.claim();
});

// Fetch event - network first, fallback to cache
self.addEventListener('fetch', (event) => {
    const { request } = event;
    const url = new URL(request.url);

    // Skip non-GET requests
    if (request.method !== 'GET') {
        return;
    }

    // Skip chrome-extension and other non-http(s) requests
    if (!url.protocol.startsWith('http')) {
        return;
    }

    // API requests: Network first, cache fallback
    if (url.pathname.startsWith('/api') || url.pathname.includes('/afico-core/')) {
        event.respondWith(
            fetch(request)
                .then((response) => {
                    // Clone response for caching
                    const responseClone = response.clone();

                    caches.open(CACHE_NAME).then((cache) => {
                        cache.put(request, responseClone);
                    });

                    return response;
                })
                .catch(() => {
                    // Return cached response if available
                    return caches.match(request).then((cachedResponse) => {
                        if (cachedResponse) {
                            return cachedResponse;
                        }

                        // Return offline page if no cache
                        return caches.match('/offline');
                    });
                })
        );
        return;
    }

    // Static assets: Cache first, network fallback
    event.respondWith(
        caches.match(request).then((cachedResponse) => {
            if (cachedResponse) {
                return cachedResponse;
            }

            return fetch(request).then((response) => {
                // Don't cache non-successful responses
                if (!response || response.status !== 200 || response.type === 'error') {
                    return response;
                }

                // Clone and cache
                const responseClone = response.clone();
                caches.open(CACHE_NAME).then((cache) => {
                    cache.put(request, responseClone);
                });

                return response;
            });
        })
    );
});

// Background sync - sync offline data when connection restored
self.addEventListener('sync', (event) => {
    console.log('[SW] Background sync:', event.tag);

    if (event.tag === 'sync-offline-data') {
        event.waitUntil(syncOfflineData());
    }
});

// Push notifications
self.addEventListener('push', (event) => {
    console.log('[SW] Push notification received');

    const options = {
        body: event.data ? event.data.text() : 'Nueva notificación',
        icon: '/icon-192.png',
        badge: '/badge-72.png',
        vibrate: [100, 50, 100],
        data: {
            dateOfArrival: Date.now(),
            primaryKey: 1,
        },
        actions: [
            {
                action: 'explore',
                title: 'Ver',
            },
            {
                action: 'close',
                title: 'Cerrar',
            },
        ],
    };

    event.waitUntil(
        self.registration.showNotification('Afico Sistema', options)
    );
});

// Notification click
self.addEventListener('notificationclick', (event) => {
    console.log('[SW] Notification clicked:', event.action);

    event.notification.close();

    if (event.action === 'explore') {
        event.waitUntil(
            clients.openWindow('/')
        );
    }
});

// Helper: Sync offline data
async function syncOfflineData() {
    try {
        // Open IndexedDB
        const db = await openIndexedDB();
        const pendingItems = await getPendingItems(db);

        console.log(`[SW] Syncing ${pendingItems.length} items`);

        for (const item of pendingItems) {
            try {
                await syncItem(item);
                await markItemSynced(db, item.id);
            } catch (error) {
                console.error('[SW] Failed to sync item:', error);
                await markItemFailed(db, item.id);
            }
        }

        console.log('[SW] Sync complete');
    } catch (error) {
        console.error('[SW] Sync failed:', error);
        throw error;
    }
}

function openIndexedDB() {
    return new Promise((resolve, reject) => {
        const request = indexedDB.open('afico_offline_db', 1);
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
    });
}

function getPendingItems(db) {
    return new Promise((resolve, reject) => {
        const transaction = db.transaction('syncQueue', 'readonly');
        const store = transaction.objectStore('syncQueue');
        const index = store.index('syncStatus');
        const request = index.getAll('PENDING');

        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
    });
}

async function syncItem(item) {
    const token = await getAuthToken();

    const response = await fetch(`${self.location.origin}/api${item.endpoint}`, {
        method: item.method || 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : '',
        },
        body: JSON.stringify(item.data),
    });

    if (!response.ok) {
        throw new Error(`Sync failed: ${response.statusText}`);
    }

    return response.json();
}

function markItemSynced(db, itemId) {
    return new Promise((resolve, reject) => {
        const transaction = db.transaction('syncQueue', 'readwrite');
        const store = transaction.objectStore('syncQueue');
        const request = store.delete(itemId);

        request.onsuccess = () => resolve();
        request.onerror = () => reject(request.error);
    });
}

function markItemFailed(db, itemId) {
    return new Promise((resolve, reject) => {
        const transaction = db.transaction('syncQueue', 'readwrite');
        const store = transaction.objectStore('syncQueue');
        const getRequest = store.get(itemId);

        getRequest.onsuccess = () => {
            const item = getRequest.result;
            if (item) {
                item.syncStatus = 'FAILED';
                item.lastError = new Date().toISOString();
                store.put(item);
            }
            resolve();
        };

        getRequest.onerror = () => reject(getRequest.error);
    });
}

async function getAuthToken() {
    // Try to get token from IndexedDB or cache
    try {
        const cache = await caches.open(CACHE_NAME);
        const response = await cache.match('/auth-token');
        if (response) {
            const data = await response.json();
            return data.token;
        }
    } catch {
        return null;
    }

    return null;
}

console.log('[SW] Service Worker loaded');

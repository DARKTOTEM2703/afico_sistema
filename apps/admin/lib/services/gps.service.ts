/**
 * GPS Service - Geolocation tracking and navigation
 * SRS v2.2: RF-03 (GPS audit), RF-05 (Native navigation)
 * Features: Real-time tracking, route planning, native maps integration
 */

export interface GPSCoordinates {
    latitude: number;
    longitude: number;
    accuracy?: number;
    altitude?: number;
    heading?: number;
    speed?: number;
    timestamp: number;
}

export interface GPSAuditRecord {
    id?: string;
    entityType: 'PAYMENT' | 'VISIT' | 'COLLECTION';
    entityId: string;
    latitude: number;
    longitude: number;
    accuracy: number;
    recordedAt: string;
    deviceInfo?: string;
    userId?: string;
}

export interface RoutePoint {
    id: string;
    name: string;
    address: string;
    latitude: number;
    longitude: number;
    order?: number;
    visited?: boolean;
    visitedAt?: string;
}

export interface RouteOptimization {
    originalDistance: number;
    optimizedDistance: number;
    estimatedDuration: number;
    points: RoutePoint[];
}

class GPSService {
    private watchId: number | null = null;
    private currentPosition: GPSCoordinates | null = null;

    /**
     * Get current GPS position
     */
    async getCurrentPosition(): Promise<GPSCoordinates> {
        return new Promise((resolve, reject) => {
            if (!navigator.geolocation) {
                reject(new Error('Geolocation is not supported by this browser'));
                return;
            }

            navigator.geolocation.getCurrentPosition(
                (position) => {
                    const coords: GPSCoordinates = {
                        latitude: position.coords.latitude,
                        longitude: position.coords.longitude,
                        accuracy: position.coords.accuracy,
                        altitude: position.coords.altitude || undefined,
                        heading: position.coords.heading || undefined,
                        speed: position.coords.speed || undefined,
                        timestamp: position.timestamp,
                    };

                    this.currentPosition = coords;
                    resolve(coords);
                },
                (error) => {
                    reject(this.handleGeolocationError(error));
                },
                {
                    enableHighAccuracy: true,
                    timeout: 10000,
                    maximumAge: 0,
                }
            );
        });
    }

    /**
     * Start watching position (real-time tracking)
     */
    watchPosition(
        onUpdate: (position: GPSCoordinates) => void,
        onError?: (error: Error) => void
    ): number {
        if (!navigator.geolocation) {
            throw new Error('Geolocation is not supported');
        }

        this.watchId = navigator.geolocation.watchPosition(
            (position) => {
                const coords: GPSCoordinates = {
                    latitude: position.coords.latitude,
                    longitude: position.coords.longitude,
                    accuracy: position.coords.accuracy,
                    altitude: position.coords.altitude || undefined,
                    heading: position.coords.heading || undefined,
                    speed: position.coords.speed || undefined,
                    timestamp: position.timestamp,
                };

                this.currentPosition = coords;
                onUpdate(coords);
            },
            (error) => {
                if (onError) {
                    onError(this.handleGeolocationError(error));
                }
            },
            {
                enableHighAccuracy: true,
                timeout: 5000,
                maximumAge: 1000,
            }
        );

        return this.watchId;
    }

    /**
     * Stop watching position
     */
    clearWatch(): void {
        if (this.watchId !== null) {
            navigator.geolocation.clearWatch(this.watchId);
            this.watchId = null;
        }
    }

    /**
     * Calculate distance between two points (Haversine formula)
     * Returns distance in kilometers
     */
    calculateDistance(
        lat1: number,
        lon1: number,
        lat2: number,
        lon2: number
    ): number {
        const R = 6371; // Earth's radius in km
        const dLat = this.toRad(lat2 - lat1);
        const dLon = this.toRad(lon2 - lon1);

        const a =
            Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(this.toRad(lat1)) *
            Math.cos(this.toRad(lat2)) *
            Math.sin(dLon / 2) *
            Math.sin(dLon / 2);

        const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        const distance = R * c;

        return distance;
    }

    /**
     * Check if coordinates are within accuracy threshold
     */
    isAccurate(coordinates: GPSCoordinates, maxAccuracyMeters: number = 50): boolean {
        return (coordinates.accuracy || Infinity) <= maxAccuracyMeters;
    }

    /**
     * Open native navigation app
     * Supports: Google Maps (Android), Apple Maps (iOS), Web fallback
     */
    openNativeNavigation(
        latitude: number,
        longitude: number,
        label?: string
    ): void {
        if (typeof window === 'undefined') return;

        const isIOS = /iPad|iPhone|iPod/.test(navigator.userAgent);
        const isAndroid = /Android/.test(navigator.userAgent);

        let url: string;

        if (isIOS) {
            // Apple Maps
            url = `maps://maps.apple.com/?daddr=${latitude},${longitude}&dirflg=d`;
            if (label) {
                url += `&q=${encodeURIComponent(label)}`;
            }
        } else if (isAndroid) {
            // Google Maps (Android)
            url = `google.navigation:q=${latitude},${longitude}`;
        } else {
            // Web fallback - Google Maps
            url = `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`;
            if (label) {
                url += `&destination_place_id=${encodeURIComponent(label)}`;
            }
        }

        // Try to open native app, fallback to web
        window.location.href = url;

        // Fallback after 1 second if native app doesn't open
        setTimeout(() => {
            if (document.visibilityState === 'visible') {
                window.open(
                    `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`,
                    '_blank'
                );
            }
        }, 1000);
    }

    /**
     * Open navigation to multiple waypoints
     */
    openMultiPointNavigation(waypoints: RoutePoint[]): void {
        if (typeof window === 'undefined' || waypoints.length === 0) return;

        const destination = waypoints[waypoints.length - 1];
        const intermediates = waypoints.slice(0, -1);

        let url = `https://www.google.com/maps/dir/?api=1&destination=${destination.latitude},${destination.longitude}`;

        if (intermediates.length > 0) {
            const waypointsParam = intermediates
                .map((wp) => `${wp.latitude},${wp.longitude}`)
                .join('|');
            url += `&waypoints=${waypointsParam}`;
        }

        window.open(url, '_blank');
    }

    /**
     * Create GPS audit record for payment/visit
     */
    async createAuditRecord(record: Omit<GPSAuditRecord, 'id' | 'recordedAt'>): Promise<GPSAuditRecord> {
        // This would call the backend API
        // For now, return the record with generated fields
        return {
            ...record,
            id: this.generateId(),
            recordedAt: new Date().toISOString(),
        };
    }

    /**
     * Get current location as audit record
     */
    async getCurrentLocationAudit(
        entityType: GPSAuditRecord['entityType'],
        entityId: string
    ): Promise<GPSAuditRecord> {
        const position = await this.getCurrentPosition();

        return {
            entityType,
            entityId,
            latitude: position.latitude,
            longitude: position.longitude,
            accuracy: position.accuracy || 0,
            recordedAt: new Date().toISOString(),
            deviceInfo: this.getDeviceInfo(),
        };
    }

    /**
     * Request permission for GPS
     */
    async requestPermission(): Promise<PermissionStatus | null> {
        if (!navigator.permissions) return null;

        try {
            return await navigator.permissions.query({ name: 'geolocation' as PermissionName });
        } catch {
            return null;
        }
    }

    /**
     * Check if GPS permission is granted
     */
    async hasPermission(): Promise<boolean> {
        const status = await this.requestPermission();
        return status?.state === 'granted';
    }

    // Helper methods

    private toRad(degrees: number): number {
        return degrees * (Math.PI / 180);
    }

    private handleGeolocationError(error: GeolocationPositionError): Error {
        switch (error.code) {
            case error.PERMISSION_DENIED:
                return new Error('GPS permission denied');
            case error.POSITION_UNAVAILABLE:
                return new Error('GPS position unavailable');
            case error.TIMEOUT:
                return new Error('GPS request timeout');
            default:
                return new Error('Unknown GPS error');
        }
    }

    private getDeviceInfo(): string {
        if (typeof navigator === 'undefined') return 'unknown';

        return `${navigator.userAgent} | ${navigator.platform}`;
    }

    private generateId(): string {
        return `gps_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
    }

    /**
     * Format coordinates for display
     */
    formatCoordinates(lat: number, lon: number, decimals: number = 6): string {
        return `${lat.toFixed(decimals)}, ${lon.toFixed(decimals)}`;
    }

    /**
     * Get current cached position
     */
    getCachedPosition(): GPSCoordinates | null {
        return this.currentPosition;
    }
}

export const gpsService = new GPSService();
export default gpsService;

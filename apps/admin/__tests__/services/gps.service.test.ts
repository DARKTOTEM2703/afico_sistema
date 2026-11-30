/**
 * GPS Service Tests
 * SRS v2.2: RF-03 (GPS audit), RF-05 (Navigation)
 */

import { gpsService } from '@/lib/services/gps.service';

describe('GPSService', () => {
    beforeEach(() => {
        jest.clearAllMocks();
    });

    describe('getCurrentPosition', () => {
        it('should return GPS coordinates successfully', async () => {
            const mockPosition = {
                coords: {
                    latitude: -34.397,
                    longitude: 150.644,
                    accuracy: 10,
                    altitude: null,
                    altitudeAccuracy: null,
                    heading: null,
                    speed: null,
                },
                timestamp: Date.now(),
            };

            (navigator.geolocation.getCurrentPosition as jest.Mock).mockImplementation(
                (success) => success(mockPosition)
            );

            const result = await gpsService.getCurrentPosition();

            expect(result.latitude).toBe(-34.397);
            expect(result.longitude).toBe(150.644);
            expect(result.accuracy).toBe(10);
        });

        it('should throw error when GPS permission denied', async () => {
            const mockError = {
                code: 1,
                message: 'User denied geolocation',
                PERMISSION_DENIED: 1,
                POSITION_UNAVAILABLE: 2,
                TIMEOUT: 3,
            };

            (navigator.geolocation.getCurrentPosition as jest.Mock).mockImplementation(
                (_, error) => error(mockError)
            );

            await expect(gpsService.getCurrentPosition()).rejects.toThrow(
                'GPS permission denied'
            );
        });
    });

    describe('calculateDistance', () => {
        it('should calculate distance between two points correctly', () => {
            // Distance between Buenos Aires and Córdoba (Argentina)
            const distance = gpsService.calculateDistance(
                -34.6037,
                -58.3816, // Buenos Aires
                -31.4201,
                -64.1888  // Córdoba
            );

            // Expected distance is approximately 643 km
            expect(distance).toBeGreaterThan(640);
            expect(distance).toBeLessThan(650);
        });

        it('should return 0 for same coordinates', () => {
            const distance = gpsService.calculateDistance(
                -34.397,
                150.644,
                -34.397,
                150.644
            );

            expect(distance).toBe(0);
        });
    });

    describe('isAccurate', () => {
        it('should return true when accuracy is within threshold', () => {
            const coordinates = {
                latitude: -34.397,
                longitude: 150.644,
                accuracy: 30,
                timestamp: Date.now(),
            };

            expect(gpsService.isAccurate(coordinates, 50)).toBe(true);
        });

        it('should return false when accuracy exceeds threshold', () => {
            const coordinates = {
                latitude: -34.397,
                longitude: 150.644,
                accuracy: 100,
                timestamp: Date.now(),
            };

            expect(gpsService.isAccurate(coordinates, 50)).toBe(false);
        });
    });

    describe('formatCoordinates', () => {
        it('should format coordinates with default decimals', () => {
            const formatted = gpsService.formatCoordinates(-34.397123, 150.644987);

            expect(formatted).toBe('-34.397123, 150.644987');
        });

        it('should format coordinates with custom decimals', () => {
            const formatted = gpsService.formatCoordinates(-34.397123, 150.644987, 2);

            expect(formatted).toBe('-34.40, 150.64');
        });
    });

    describe('openNativeNavigation', () => {
        it('should call window.location.href with correct URL', () => {
            const originalLocation = window.location;
            const mockLocation = { href: '' };
            delete (window as any).location;
            window.location = mockLocation as any;

            gpsService.openNativeNavigation(-34.397, 150.644, 'Test Location');

            // URL should contain coordinates
            expect(window.location.href).toContain('-34.397');
            expect(window.location.href).toContain('150.644');

            (window as any).location = originalLocation;
        });
    });
});

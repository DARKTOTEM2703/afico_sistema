/**
 * Auth Service Tests
 * SRS v2.2: RF-07 (Magic Link authentication)
 */

import { authService } from '@/lib/services/auth.service';
import apiService from '@/lib/services/api.service';

// Mock API service
jest.mock('@/lib/services/api.service', () => ({
    __esModule: true,
    default: {
        post: jest.fn(),
        get: jest.fn(),
        setToken: jest.fn(),
    },
}));

describe('AuthService', () => {
    beforeEach(() => {
        jest.clearAllMocks();
        localStorage.clear();
    });

    describe('sendMagicLink', () => {
        it('should send magic link successfully', async () => {
            const mockResponse = {
                message: 'Magic link sent',
                expiresIn: 900,
            };

            (apiService.post as jest.Mock).mockResolvedValue(mockResponse);

            const result = await authService.sendMagicLink({
                email: 'test@example.com',
                userType: 'CLIENT',
            });

            expect(apiService.post).toHaveBeenCalledWith('/auth/magic-link', {
                email: 'test@example.com',
                userType: 'CLIENT',
            });
            expect(result).toEqual(mockResponse);
        });

        it('should throw error on invalid email', async () => {
            (apiService.post as jest.Mock).mockRejectedValue(
                new Error('Invalid email address')
            );

            await expect(
                authService.sendMagicLink({
                    email: 'invalid-email',
                    userType: 'CLIENT',
                })
            ).rejects.toThrow('Invalid email address');
        });
    });

    describe('verifyMagicLink', () => {
        it('should verify magic link and set token', async () => {
            const mockResponse = {
                accessToken: 'test-token-123',
                refreshToken: 'refresh-token-456',
                user: {
                    id: 'user-123',
                    email: 'test@example.com',
                    role: 'CLIENT',
                },
                expiresIn: 3600,
            };

            (apiService.post as jest.Mock).mockResolvedValue(mockResponse);

            const result = await authService.verifyMagicLink('magic-token-abc');

            expect(apiService.post).toHaveBeenCalledWith('/auth/magic-link/verify', {
                token: 'magic-token-abc',
            });
            expect(apiService.setToken).toHaveBeenCalledWith('test-token-123');
            expect(result).toEqual(mockResponse);
        });

        it('should throw error on invalid token', async () => {
            (apiService.post as jest.Mock).mockRejectedValue(
                new Error('Invalid or expired token')
            );

            await expect(authService.verifyMagicLink('invalid-token')).rejects.toThrow(
                'Invalid or expired token'
            );
        });
    });

    describe('getCurrentUser', () => {
        it('should get current user', async () => {
            const mockUser = {
                id: 'user-123',
                email: 'test@example.com',
                name: 'Test User',
                role: 'CLIENT',
            };

            (apiService.get as jest.Mock).mockResolvedValue(mockUser);

            const result = await authService.getCurrentUser();

            expect(apiService.get).toHaveBeenCalledWith('/auth/me');
            expect(result).toEqual(mockUser);
        });
    });

    describe('logout', () => {
        it('should logout and clear token', async () => {
            (apiService.post as jest.Mock).mockResolvedValue({});

            await authService.logout();

            expect(apiService.post).toHaveBeenCalledWith('/auth/logout');
            expect(apiService.setToken).toHaveBeenCalledWith(null);
        });

        it('should clear token even if API call fails', async () => {
            (apiService.post as jest.Mock).mockRejectedValue(
                new Error('Network error')
            );

            await authService.logout();

            expect(apiService.setToken).toHaveBeenCalledWith(null);
        });
    });

    describe('isTokenExpired', () => {
        it('should return false for valid token', () => {
            // Create token that expires in 1 hour
            const futureTimestamp = Math.floor(Date.now() / 1000) + 3600;
            const payload = btoa(JSON.stringify({ exp: futureTimestamp }));
            const token = `header.${payload}.signature`;

            expect(authService.isTokenExpired(token)).toBe(false);
        });

        it('should return true for expired token', () => {
            // Create token that expired 1 hour ago
            const pastTimestamp = Math.floor(Date.now() / 1000) - 3600;
            const payload = btoa(JSON.stringify({ exp: pastTimestamp }));
            const token = `header.${payload}.signature`;

            expect(authService.isTokenExpired(token)).toBe(true);
        });

        it('should return true for invalid token', () => {
            expect(authService.isTokenExpired('invalid-token')).toBe(true);
        });
    });
});

/**
 * WebSocket Service - Real-time GPS tracking
 * SRS v2.2: RF-03 (Real-time GPS audit trail)
 * Backend: NEXT_PUBLIC_GPS_WS_URL
 */

import type { GPSCoordinates } from './gps.service';
import { envConfig } from '@/lib/config/env.config';

export interface WebSocketMessage {
    type: 'GPS_UPDATE' | 'PAYMENT_UPDATE' | 'LOAN_UPDATE' | 'PING' | 'PONG';
    payload: any;
    timestamp: string;
}

export interface GPSUpdateMessage {
    userId: string;
    userName: string;
    role: 'COLLECTOR' | 'ADMIN';
    coordinates: GPSCoordinates;
    battery?: number;
    isMoving?: boolean;
}

export type ConnectionStatus = 'CONNECTING' | 'CONNECTED' | 'DISCONNECTED' | 'ERROR';

class WebSocketService {
    private ws: WebSocket | null = null;
    private reconnectAttempts = 0;
    private maxReconnectAttempts = 5;
    private reconnectDelay = 3000;
    private reconnectTimeout: NodeJS.Timeout | null = null;
    private pingInterval: NodeJS.Timeout | null = null;
    private listeners: Map<string, Array<(data: any) => void>> = new Map();
    private statusListeners: Array<(status: ConnectionStatus) => void> = [];
    private currentStatus: ConnectionStatus = 'DISCONNECTED';

    /**
     * Connect to WebSocket server
     */
    connect(url: string = envConfig.gpsWsUrl, token?: string): void {
        if (this.ws?.readyState === WebSocket.OPEN) {
            console.warn('WebSocket already connected');
            return;
        }

        try {
            // Add token to URL if provided
            const wsUrl = token ? `${url}?token=${token}` : url;

            this.updateStatus('CONNECTING');
            this.ws = new WebSocket(wsUrl);

            this.ws.onopen = () => {
                console.log('WebSocket connected');
                this.updateStatus('CONNECTED');
                this.reconnectAttempts = 0;
                this.startPingPong();
            };

            this.ws.onmessage = (event) => {
                try {
                    const message: WebSocketMessage = JSON.parse(event.data);
                    this.handleMessage(message);
                } catch (error) {
                    console.error('Failed to parse WebSocket message:', error);
                }
            };

            this.ws.onerror = (error) => {
                console.error('WebSocket error:', error);
                this.updateStatus('ERROR');
            };

            this.ws.onclose = () => {
                console.log('WebSocket disconnected');
                this.updateStatus('DISCONNECTED');
                this.stopPingPong();
                this.attemptReconnect(url, token);
            };
        } catch (error) {
            console.error('Failed to connect WebSocket:', error);
            this.updateStatus('ERROR');
            this.attemptReconnect(url, token);
        }
    }

    /**
     * Disconnect from WebSocket
     */
    disconnect(): void {
        if (this.reconnectTimeout) {
            clearTimeout(this.reconnectTimeout);
            this.reconnectTimeout = null;
        }

        this.stopPingPong();

        if (this.ws) {
            this.ws.close();
            this.ws = null;
        }

        this.updateStatus('DISCONNECTED');
        this.reconnectAttempts = 0;
    }

    /**
     * Send message to server
     */
    send(message: WebSocketMessage): void {
        if (!this.ws || this.ws.readyState !== WebSocket.OPEN) {
            throw new Error('WebSocket not connected');
        }

        this.ws.send(JSON.stringify(message));
    }

    /**
     * Send GPS update
     */
    sendGPSUpdate(data: GPSUpdateMessage): void {
        this.send({
            type: 'GPS_UPDATE',
            payload: data,
            timestamp: new Date().toISOString(),
        });
    }

    /**
     * Subscribe to message type
     */
    on(type: WebSocketMessage['type'], callback: (data: any) => void): () => void {
        if (!this.listeners.has(type)) {
            this.listeners.set(type, []);
        }

        this.listeners.get(type)!.push(callback);

        // Return unsubscribe function
        return () => {
            const callbacks = this.listeners.get(type);
            if (callbacks) {
                const index = callbacks.indexOf(callback);
                if (index > -1) {
                    callbacks.splice(index, 1);
                }
            }
        };
    }

    /**
     * Subscribe to connection status
     */
    onStatusChange(callback: (status: ConnectionStatus) => void): () => void {
        this.statusListeners.push(callback);

        // Immediately notify current status
        callback(this.currentStatus);

        // Return unsubscribe function
        return () => {
            const index = this.statusListeners.indexOf(callback);
            if (index > -1) {
                this.statusListeners.splice(index, 1);
            }
        };
    }

    /**
     * Get current connection status
     */
    getStatus(): ConnectionStatus {
        return this.currentStatus;
    }

    /**
     * Check if connected
     */
    isConnected(): boolean {
        return this.ws?.readyState === WebSocket.OPEN;
    }

    // Private methods

    private handleMessage(message: WebSocketMessage): void {
        const callbacks = this.listeners.get(message.type);
        if (callbacks) {
            callbacks.forEach((callback) => callback(message.payload));
        }

        // Handle PING/PONG
        if (message.type === 'PING') {
            this.send({
                type: 'PONG',
                payload: {},
                timestamp: new Date().toISOString(),
            });
        }
    }

    private updateStatus(status: ConnectionStatus): void {
        this.currentStatus = status;
        this.statusListeners.forEach((listener) => listener(status));
    }

    private attemptReconnect(url: string, token?: string): void {
        if (this.reconnectAttempts >= this.maxReconnectAttempts) {
            console.error('Max reconnect attempts reached');
            return;
        }

        this.reconnectAttempts++;
        const delay = this.reconnectDelay * this.reconnectAttempts;

        console.log(`Attempting to reconnect in ${delay}ms (attempt ${this.reconnectAttempts}/${this.maxReconnectAttempts})`);

        this.reconnectTimeout = setTimeout(() => {
            this.connect(url, token);
        }, delay);
    }

    private startPingPong(): void {
        this.pingInterval = setInterval(() => {
            if (this.isConnected()) {
                this.send({
                    type: 'PING',
                    payload: {},
                    timestamp: new Date().toISOString(),
                });
            }
        }, 30000); // Ping every 30 seconds
    }

    private stopPingPong(): void {
        if (this.pingInterval) {
            clearInterval(this.pingInterval);
            this.pingInterval = null;
        }
    }
}

export const websocketService = new WebSocketService();
export default websocketService;

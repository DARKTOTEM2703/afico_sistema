/**
 * Payment Gateway Service - Integration with external payment providers
 * SRS v2.2: RF-08 (Mercado Pago, Stripe, manual payments)
 * Supports: Mercado Pago, Stripe, Manual Cash
 */

import apiService from './api.service';

export type PaymentGateway = 'MERCADO_PAGO' | 'STRIPE' | 'MANUAL_CASH' | 'MANUAL_TRANSFER';

export interface PaymentGatewayConfig {
    gateway: PaymentGateway;
    enabled: boolean;
    publicKey?: string;
    webhookUrl?: string;
    supportedCurrencies: string[];
}

export interface CreatePaymentIntentRequest {
    loanId: string;
    amount: number;
    currency: string;
    gateway: PaymentGateway;
    metadata?: Record<string, any>;
    returnUrl?: string;
    cancelUrl?: string;
}

export interface PaymentIntent {
    id: string;
    gateway: PaymentGateway;
    amount: number;
    currency: string;
    status: 'PENDING' | 'PROCESSING' | 'SUCCEEDED' | 'FAILED' | 'CANCELED';
    paymentUrl?: string;
    externalId?: string;
    metadata?: Record<string, any>;
    createdAt: string;
    expiresAt?: string;
}

export interface PaymentWebhookEvent {
    id: string;
    gateway: PaymentGateway;
    eventType: string;
    paymentIntentId: string;
    externalPaymentId: string;
    status: string;
    receivedAt: string;
    rawPayload: any;
}

export interface MercadoPagoPreference {
    id: string;
    initPoint: string;
    sandboxInitPoint?: string;
}

export interface StripeSession {
    id: string;
    url: string;
    paymentStatus: string;
}

class PaymentGatewayService {
    private readonly basePath = '/payment-gateways';

    /**
     * Get available payment gateways
     */
    async getAvailableGateways(): Promise<PaymentGatewayConfig[]> {
        return apiService.get<PaymentGatewayConfig[]>(`${this.basePath}/available`);
    }

    /**
     * Create payment intent
     * Returns payment URL for redirect or processing
     */
    async createPaymentIntent(request: CreatePaymentIntentRequest): Promise<PaymentIntent> {
        return apiService.post<PaymentIntent>(`${this.basePath}/intents`, request);
    }

    /**
     * Get payment intent status
     */
    async getPaymentIntent(intentId: string): Promise<PaymentIntent> {
        return apiService.get<PaymentIntent>(`${this.basePath}/intents/${intentId}`);
    }

    /**
     * Cancel payment intent
     */
    async cancelPaymentIntent(intentId: string): Promise<void> {
        return apiService.post(`${this.basePath}/intents/${intentId}/cancel`);
    }

    /**
     * Mercado Pago: Create preference
     */
    async createMercadoPagoPreference(
        loanId: string,
        amount: number,
        metadata?: Record<string, any>
    ): Promise<MercadoPagoPreference> {
        return apiService.post<MercadoPagoPreference>(
            `${this.basePath}/mercadopago/preferences`,
            {
                loanId,
                amount,
                currency: 'ARS', // Argentine Peso
                metadata,
            }
        );
    }

    /**
     * Stripe: Create checkout session
     */
    async createStripeSession(
        loanId: string,
        amount: number,
        metadata?: Record<string, any>
    ): Promise<StripeSession> {
        return apiService.post<StripeSession>(`${this.basePath}/stripe/sessions`, {
            loanId,
            amount,
            currency: 'USD',
            metadata,
        });
    }

    /**
     * Manual payment: Record cash payment
     * Used by collectors in the field
     */
    async recordManualPayment(data: {
        loanId: string;
        amount: number;
        paymentMethod: 'CASH' | 'TRANSFER';
        reference?: string;
        notes?: string;
        gpsLatitude?: number;
        gpsLongitude?: number;
    }): Promise<{ paymentId: string }> {
        return apiService.post<{ paymentId: string }>(
            `${this.basePath}/manual/payments`,
            data
        );
    }

    /**
     * Get payment history for a loan
     */
    async getLoanPaymentHistory(loanId: string): Promise<PaymentIntent[]> {
        return apiService.get<PaymentIntent[]>(`${this.basePath}/loans/${loanId}/payments`);
    }

    /**
     * Webhook events (for admin dashboard)
     */
    async getWebhookEvents(filters?: {
        gateway?: PaymentGateway;
        startDate?: string;
        endDate?: string;
        status?: string;
    }): Promise<PaymentWebhookEvent[]> {
        return apiService.get<PaymentWebhookEvent[]>(`${this.basePath}/webhooks/events`, {
            params: filters,
        });
    }

    /**
     * Retry failed webhook
     */
    async retryWebhook(eventId: string): Promise<void> {
        return apiService.post(`${this.basePath}/webhooks/events/${eventId}/retry`);
    }

    /**
     * Helper: Redirect user to payment gateway
     */
    redirectToPayment(paymentUrl: string): void {
        if (typeof window !== 'undefined') {
            window.location.href = paymentUrl;
        }
    }

    /**
     * Helper: Open payment in new window/tab
     */
    openPaymentWindow(paymentUrl: string, width: number = 800, height: number = 600): Window | null {
        if (typeof window === 'undefined') return null;

        const left = window.screen.width / 2 - width / 2;
        const top = window.screen.height / 2 - height / 2;

        return window.open(
            paymentUrl,
            'payment_window',
            `width=${width},height=${height},left=${left},top=${top},resizable=yes,scrollbars=yes`
        );
    }

    /**
     * Helper: Check if gateway is available
     */
    async isGatewayAvailable(gateway: PaymentGateway): Promise<boolean> {
        const gateways = await this.getAvailableGateways();
        return gateways.some((g) => g.gateway === gateway && g.enabled);
    }

    /**
     * Helper: Format amount for display
     */
    formatAmount(amount: number, currency: string = 'USD'): string {
        return new Intl.NumberFormat('es-AR', {
            style: 'currency',
            currency: currency,
        }).format(amount);
    }

    /**
     * Helper: Validate payment amount
     */
    validateAmount(amount: number): { valid: boolean; error?: string } {
        if (amount <= 0) {
            return { valid: false, error: 'Amount must be greater than 0' };
        }

        if (amount > 1000000) {
            return { valid: false, error: 'Amount exceeds maximum limit' };
        }

        return { valid: true };
    }
}

export const paymentGatewayService = new PaymentGatewayService();
export default paymentGatewayService;

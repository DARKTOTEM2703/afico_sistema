/**
 * Mercado Pago Service - Client-side integration with Checkout API
 * Handles embedded payment form using Checkout API + API de Pagos
 * Card token is captured client-side and sent to backend for processing
 */

import apiService from './api.service';

declare global {
  interface Window {
    MercadoPago?: any;
  }
}

export interface CardToken {
  cardNumber: string;
  cardholderName: string;
  cardholderEmail: string;
  expirationMonth: string;
  expirationYear: string;
  cvv: string;
}

export interface ProcessPaymentRequest {
  loanId: number;
  amount: number;
  description: string;
  cardToken: string;
  cardholderName: string;
  cardholderEmail: string;
  installments?: number;
}

export interface ProcessPaymentResponse {
  success: boolean;
  message?: string;
  paymentId?: string;
  status?: string;
  error?: string;
}

class MercadoPagoService {
  private readonly basePath = '/payments/mercadopago';
  private publicKey: string | null = null;
  private mpInstance: any = null;

  /**
   * Initialize Mercado Pago SDK with public key
   */
  async initialize(): Promise<string> {
    if (this.mpInstance && this.publicKey) {
      return this.publicKey;
    }

    try {
      // Get public key from backend
      const { publicKey } = await apiService.get<{ publicKey: string }>(
        `${this.basePath}/public-key`
      );

      this.publicKey = publicKey;

      // Load Mercado Pago SDK dynamically if not already loaded
      if (!window.MercadoPago) {
        await this.loadMercadoPagoSDK();
      }

      // Initialize MercadoPago instance
      this.mpInstance = new window.MercadoPago(publicKey, {
        locale: 'es-MX'
      });

      return publicKey;
    } catch (error) {
      console.error('Failed to initialize Mercado Pago:', error);
      throw error;
    }
  }

  /**
   * Load Mercado Pago SDK script dynamically
   */
  private async loadMercadoPagoSDK(): Promise<void> {
    return new Promise((resolve, reject) => {
      if (window.MercadoPago) {
        resolve();
        return;
      }

      const script = document.createElement('script');
      script.src = 'https://sdk.mercadopago.com/js/v2';
      script.async = true;

      script.onload = () => {
        resolve();
      };

      script.onerror = () => {
        reject(new Error('Failed to load Mercado Pago SDK'));
      };

      document.head.appendChild(script);
    });
  }

  /**
   * Create a card token from card details
   * This is done client-side for security
   */
  async createCardToken(cardData: CardToken): Promise<string> {
    if (!this.mpInstance) {
      await this.initialize();
    }

    return new Promise((resolve, reject) => {
      this.mpInstance.cardToken.create(
        {
          cardNumber: cardData.cardNumber.replace(/\s/g, ''),
          cardholderName: cardData.cardholderName,
          cardholderEmail: cardData.cardholderEmail,
          expirationMonth: cardData.expirationMonth,
          expirationYear: cardData.expirationYear,
          securityCode: cardData.cvv
        },
        (status: number, response: any) => {
          if (status !== 201) {
            reject(new Error(response.cause?.[0]?.description || 'Failed to create card token'));
          } else {
            resolve(response.id);
          }
        }
      );
    });
  }

  /**
   * Process payment on backend with card token
   * Backend will use API de Pagos to process the actual payment
   */
  async processPayment(request: ProcessPaymentRequest): Promise<ProcessPaymentResponse> {
    return apiService.post<ProcessPaymentResponse>(
      `${this.basePath}/process-payment`,
      request
    );
  }

  /**
   * Get the public key for Mercado Pago SDK initialization
   */
  async getPublicKey(): Promise<{ publicKey: string }> {
    if (this.publicKey) {
      return { publicKey: this.publicKey };
    }

    return apiService.get<{ publicKey: string }>(`${this.basePath}/public-key`);
  }

  /**
   * Create payment with token
   * Main method to be called from UI
   */
  async createPayment(
    loanId: number,
    amount: number,
    description: string,
    cardData: CardToken,
    installments: number = 1
  ): Promise<ProcessPaymentResponse> {
    try {
      // Initialize if needed
      await this.initialize();

      // Step 1: Create card token on client side
      const cardToken = await this.createCardToken(cardData);

      // Step 2: Send token to backend for payment processing
      const response = await this.processPayment({
        loanId,
        amount,
        description,
        cardToken,
        cardholderName: cardData.cardholderName,
        cardholderEmail: cardData.cardholderEmail,
        installments
      });

      return response;
    } catch (error) {
      console.error('Payment creation error:', error);
      throw error;
    }
  }
}

export const mercadoPagoService = new MercadoPagoService();
export default mercadoPagoService;

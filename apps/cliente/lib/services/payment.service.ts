/**
 * Payment Service - API client for payment operations
 * SRS v2.2: RF-06 (GPS tracking), CE-01 (partial payments)
 */

import apiService from './api.service';
import type {
  ProcessPaymentRequest,
  PaymentResponse,
  PaginatedResponse,
} from '@/lib/types/api.types';

export interface ClientPaymentView {
  id: number;
  paymentDate: string;
  paymentMethod: string;
  amount: number;
  status: string;
}

class PaymentService {
  private readonly basePath = '/payments';

  async processPayment(request: ProcessPaymentRequest): Promise<PaymentResponse> {
    return apiService.post<PaymentResponse>(this.basePath, request);
  }

  async getPaymentById(paymentId: number): Promise<PaymentResponse> {
    return apiService.get<PaymentResponse>(`${this.basePath}/${paymentId}`);
  }

  // Portal publico: historial del cliente dueño del magic link (sin JWT)
  async getPaymentsByMagicLink(token: string): Promise<ClientPaymentView[]> {
    return apiService.get<ClientPaymentView[]>(`${this.basePath}/by-magic-link/${token}`);
  }

  async getLoanPayments(loanId: number): Promise<PaymentResponse[]> {
    return apiService.get<PaymentResponse[]>(`${this.basePath}/loan/${loanId}`);
  }

  async getAllPayments(
    page: number = 0,
    size: number = 20,
    filters?: {
      loanId?: number;
      clientId?: number;
      status?: string;
      startDate?: string;
      endDate?: string;
      collectorId?: number;
    }
  ): Promise<PaginatedResponse<PaymentResponse>> {
    return apiService.getPaginated<PaymentResponse>(this.basePath, page, size, filters);
  }

  async getTodayPayments(collectorId?: number): Promise<PaymentResponse[]> {
    const params = collectorId ? { collectorId } : {};
    return apiService.get<PaymentResponse[]>(`${this.basePath}/today`, params);
  }

  async getOverduePayments(clientId?: number): Promise<PaymentResponse[]> {
    const params = clientId ? { clientId } : {};
    return apiService.get<PaymentResponse[]>(`${this.basePath}/overdue`, params);
  }

  // CE-03, CE-04: Sync offline payments
  async syncOfflinePayments(payments: ProcessPaymentRequest[]): Promise<{
    successful: number;
    failed: Array<{ payment: ProcessPaymentRequest; error: string }>;
  }> {
    return apiService.post(`${this.basePath}/sync`, { payments });
  }
}

export const paymentService = new PaymentService();
export default paymentService;

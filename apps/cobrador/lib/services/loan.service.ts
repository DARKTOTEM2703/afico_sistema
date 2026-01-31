/**
 * Loan Service - API client for loan operations (Cobrador app)
 */

import apiService from './api.service';
import type { LoanResponse } from '@/lib/types/api.types';

class LoanService {
  private readonly basePath = '/loans';

  async getAllLoans(): Promise<LoanResponse[]> {
    return apiService.get<LoanResponse[]>(this.basePath);
  }

  async getLoanById(loanId: string): Promise<LoanResponse> {
    return apiService.get<LoanResponse>(`${this.basePath}/${loanId}`);
  }

  async processPayment(loanId: string, data: { amount: number; paymentMethod: string; gpsLatitude?: number; gpsLongitude?: number }): Promise<void> {
    await apiService.post(`${this.basePath}/${loanId}/payments`, data);
  }
}

export const loanService = new LoanService();
export default loanService;

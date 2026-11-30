/**
 * Loan Service - API client for loan operations
 * Hexagonal Architecture: Adapter for external API
 */

import apiService from './api.service';
import type {
  CreateLoanRequest,
  LoanResponse,
  AmortizationScheduleResponse,
} from '@/lib/types/api.types';

class LoanService {
  private readonly basePath = '/loans';

  async createLoan(request: CreateLoanRequest): Promise<LoanResponse> {
    return apiService.post<LoanResponse>(this.basePath, request);
  }

  async getLoanById(loanId: string): Promise<LoanResponse> {
    return apiService.get<LoanResponse>(`${this.basePath}/${loanId}`);
  }

  async getClientLoans(clientId: string): Promise<LoanResponse[]> {
    return apiService.get<LoanResponse[]>(`${this.basePath}?clientId=${clientId}`);
  }

  async getAllLoans(): Promise<LoanResponse[]> {
    return apiService.get<LoanResponse[]>(this.basePath);
  }

  async getAmortizationSchedule(loanId: string): Promise<AmortizationScheduleResponse> {
    return apiService.get<AmortizationScheduleResponse>(
      `${this.basePath}/${loanId}/amortization`
    );
  }

  async refinanceLoan(loanId: string): Promise<LoanResponse> {
    return apiService.post<LoanResponse>(`${this.basePath}/${loanId}/refinance`, {});
  }

  async processPayment(loanId: string, data: { amount: number; paymentMethod: string; gpsLatitude?: number; gpsLongitude?: number }): Promise<void> {
    await apiService.post(`${this.basePath}/${loanId}/payments`, data);
  }

  async approveLoan(loanId: string): Promise<LoanResponse> {
    return apiService.put<LoanResponse>(`${this.basePath}/${loanId}/approve`);
  }

  async cancelLoan(loanId: string, reason: string): Promise<void> {
    return apiService.delete(`${this.basePath}/${loanId}?reason=${encodeURIComponent(reason)}`);
  }
}

export const loanService = new LoanService();
export default loanService;

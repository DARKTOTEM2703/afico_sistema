/**
 * Loan Service - API client for loan operations
 * Hexagonal Architecture: Adapter for external API
 */

import apiService from './api.service';
import type {
  CreateLoanRequest,
  LoanResponse,
  AmortizationScheduleResponse,
  RefinanceLoanRequest,
  PaginatedResponse,
} from '@/lib/types/api.types';

class LoanService {
  private readonly basePath = '/loans';

  async createLoan(request: CreateLoanRequest): Promise<LoanResponse> {
    return apiService.post<LoanResponse>(this.basePath, request);
  }

  async getLoanById(loanId: number): Promise<LoanResponse> {
    return apiService.get<LoanResponse>(`${this.basePath}/${loanId}`);
  }

  async getClientLoans(clientId: number): Promise<LoanResponse[]> {
    return apiService.get<LoanResponse[]>(`${this.basePath}?clientId=${clientId}`);
  }

  async getAllLoans(
    page: number = 0,
    size: number = 20,
    filters?: {
      status?: string;
      clientId?: number;
      startDate?: string;
      endDate?: string;
    }
  ): Promise<PaginatedResponse<LoanResponse>> {
    return apiService.getPaginated<LoanResponse>(this.basePath, page, size, filters);
  }

  async getAmortizationSchedule(loanId: number): Promise<AmortizationScheduleResponse> {
    return apiService.get<AmortizationScheduleResponse>(
      `${this.basePath}/${loanId}/amortization`
    );
  }

  async refinanceLoan(request: RefinanceLoanRequest): Promise<LoanResponse> {
    return apiService.post<LoanResponse>(`${this.basePath}/refinance`, request);
  }

  async approveLoan(loanId: number): Promise<LoanResponse> {
    return apiService.put<LoanResponse>(`${this.basePath}/${loanId}/approve`);
  }

  async cancelLoan(loanId: number, reason: string): Promise<void> {
    return apiService.delete(`${this.basePath}/${loanId}?reason=${encodeURIComponent(reason)}`);
  }
}

export const loanService = new LoanService();
export default loanService;

/**
 * Business API - Unified API service for all business operations (Cliente)
 */

import apiService from './api.service';
import loanService from './loan.service';

export const businessApi = {
    // Loan management
    loans: {
        getAll: () => apiService.get<any[]>('/api/v1/loans'),
        getById: (id: string) => apiService.get<any>(`/api/v1/loans/${id}`),
        getByClient: (clientId: string) => apiService.get<any[]>(`/api/v1/loans?clientId=${clientId}`),
        getByStatus: (status: string) => apiService.get<any[]>(`/api/v1/loans?status=${status}`),
        getActive: () => apiService.get<any[]>('/api/v1/loans?status=ACTIVE'),
        getStats: () => apiService.get<any>('/api/v1/loans/stats'),
        
        // Amortization schedule - CRÍTICO para calendario
        getAmortizationSchedule: (loanId: string) => 
            apiService.get<any[]>(`/api/v1/loans/${loanId}/amortization-schedule`),
    },

    // Payment management
    payments: {
        getAll: () => apiService.get<any[]>('/api/v1/payments'),
        getByLoan: (loanId: string) => apiService.get<any[]>(`/api/v1/payments?loanId=${loanId}`),
        getStats: () => apiService.get<any>('/api/v1/payments/stats'),
        getLoanPayments: (loanId: string) => apiService.get<any[]>(`/api/v1/loans/${loanId}/payments`),
    },
};

export default businessApi;

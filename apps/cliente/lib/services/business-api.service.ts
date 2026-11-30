/**
 * Business API - Unified API service for all business operations (Cliente)
 */

import apiService from './api.service';
import loanService from './loan.service';

export const businessApi = {
    // Loan management
    loans: {
        getAll: () => apiService.get<any[]>('/loans'),
        getById: (id: string) => apiService.get<any>(`/loans/${id}`),
        getByClient: (clientId: string) => apiService.get<any[]>(`/loans?clientId=${clientId}`),
        getByStatus: (status: string) => apiService.get<any[]>(`/loans?status=${status}`),
        getActive: () => apiService.get<any[]>('/loans?status=ACTIVE'),
        getStats: () => apiService.get<any>('/loans/stats'),
        
        // Amortization schedule - CRÍTICO para calendario
        getAmortizationSchedule: (loanId: string) => 
            apiService.get<any[]>(`/loans/${loanId}/amortization-schedule`),
    },

    // Payment management
    payments: {
        getAll: () => apiService.get<any[]>('/payments'),
        getByLoan: (loanId: string) => apiService.get<any[]>(`/payments?loanId=${loanId}`),
        getStats: () => apiService.get<any>('/payments/stats'),
        getLoanPayments: (loanId: string) => apiService.get<any[]>(`/loans/${loanId}/payments`),
    },
};

export default businessApi;

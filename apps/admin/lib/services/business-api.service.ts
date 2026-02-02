/**
 * Business API - Specific business logic endpoints
 */

import { apiService } from './api.service';

export const businessApi = {
    // Auth endpoints
    login: async (email: string, password: string) => {
        return apiService.post<any>('/api/v1/auth/login', { email, password });
    },

    // User management
    users: {
        getAll: () => apiService.get<any[]>('/api/v1/users'),
        getById: (id: string) => apiService.get<any>(`/api/v1/users/${id}`),
        getByRole: (role: string) => apiService.get<any[]>(`/api/v1/users/role/${role}`),
        create: (userData: {
            email: string;
            password: string;
            fullName: string;
            role: string;
            phoneNumber?: string;
        }) => apiService.post<any>('/api/v1/users', userData),
        updateRole: (userId: string, role: string) =>
            apiService.put<any>(`/api/v1/users/${userId}/role`, { role }),
        updateStatus: (userId: string, status: string) =>
            apiService.put<any>(`/api/v1/users/${userId}/status`, { status }),
        changePassword: (userId: string, newPassword: string) =>
            apiService.put<any>(`/api/v1/users/${userId}/password`, { newPassword }),
        getStats: () => apiService.get<Record<string, number>>('/api/v1/users/stats'),
    },

    // Client management
    clients: {
        getAll: () => apiService.get<any[]>('/api/v1/clients-api'),
        getById: (id: string) => apiService.get<any>(`/api/v1/clients-api/${id}`),
        getByEmail: (email: string) => apiService.get<any>(`/api/v1/clients-api/email/${email}`),
        getByPhone: (phone: string) => apiService.get<any>(`/api/v1/clients-api/phone/${phone}`),
        getStats: () => apiService.get<any>('/api/v1/clients-api/stats'),
    },

    // Loan management
    loans: {
        getAll: () => apiService.get<any[]>('/api/v1/loans-api'),
        getById: (id: string) => apiService.get<any>(`/api/v1/loans-api/${id}`),
        getByClient: (clientId: string) => apiService.get<any[]>(`/api/v1/loans-api/client/${clientId}`),
        getByStatus: (status: string) => apiService.get<any[]>(`/api/v1/loans-api/status/${status}`),
        getActive: () => apiService.get<any[]>('/api/v1/loans-api/active'),
        getStats: () => apiService.get<any>('/api/v1/loans-api/stats'),
        getDashboard: () => apiService.get<any>('/api/v1/loans-api/dashboard'),
        getAmortizationSchedule: (loanId: string) => 
            apiService.get<any[]>(`/api/v1/loans/${loanId}/amortization-schedule`),
    },

    // Loan Applications
    loanApplications: {
        getAll: () => apiService.get<any[]>('/api/v1/loans/applications'),
        getById: (id: string) => apiService.get<any>(`/api/v1/loans/applications/${id}`),
        create: (data: any) => apiService.post<any>('/api/v1/loans/applications', data),
    },
};

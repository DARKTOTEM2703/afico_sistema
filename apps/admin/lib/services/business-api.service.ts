/**
 * Business API - Specific business logic endpoints
 */

import { apiService } from './api.service';

export const businessApi = {
    // Auth endpoints
    login: async (email: string, password: string) => {
        return apiService.post<any>('/auth/login', { email, password });
    },

    // User management
    users: {
        getAll: () => apiService.get<any[]>('/users'),
        getById: (id: string) => apiService.get<any>(`/users/${id}`),
        getByRole: (role: string) => apiService.get<any[]>(`/users/role/${role}`),
        create: (userData: {
            email: string;
            password: string;
            fullName: string;
            role: string;
            phoneNumber?: string;
        }) => apiService.post<any>('/users', userData),
        updateRole: (userId: string, role: string) =>
            apiService.put<any>(`/users/${userId}/role`, { role }),
        updateStatus: (userId: string, status: string) =>
            apiService.put<any>(`/users/${userId}/status`, { status }),
        changePassword: (userId: string, newPassword: string) =>
            apiService.put<any>(`/users/${userId}/password`, { newPassword }),
        getStats: () => apiService.get<Record<string, number>>('/users/stats'),
    },

    // Client management
    clients: {
        getAll: () => apiService.get<any[]>('/clients-api'),
        getById: (id: string) => apiService.get<any>(`/clients-api/${id}`),
        getByEmail: (email: string) => apiService.get<any>(`/clients-api/email/${email}`),
        getByPhone: (phone: string) => apiService.get<any>(`/clients-api/phone/${phone}`),
        getStats: () => apiService.get<any>('/clients-api/stats'),
    },

    // Loan management
    loans: {
        getAll: () => apiService.get<any[]>('/loans-api'),
        getById: (id: string) => apiService.get<any>(`/loans-api/${id}`),
        getByClient: (clientId: string) => apiService.get<any[]>(`/loans-api/client/${clientId}`),
        getByStatus: (status: string) => apiService.get<any[]>(`/loans-api/status/${status}`),
        getActive: () => apiService.get<any[]>('/loans-api/active'),
        getStats: () => apiService.get<any>('/loans-api/stats'),
        getDashboard: () => apiService.get<any>('/loans-api/dashboard'),
        getAmortizationSchedule: (loanId: string) => 
            apiService.get<any[]>(`/loans/${loanId}/amortization-schedule`),
    },

    // Loan Applications
    loanApplications: {
        getAll: () => apiService.get<any[]>('/loans/applications'),
        getById: (id: string) => apiService.get<any>(`/loans/applications/${id}`),
        create: (data: any) => apiService.post<any>('/loans/applications', data),
    },
};

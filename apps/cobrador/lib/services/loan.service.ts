/**
 * Loan Service - API client for loan operations
 * Hexagonal Architecture: Adapter for external API
 * RF-06: Includes GPS coordinates for audit trail
 */

import apiService from './api.service';
import type {
  CreateLoanRequest,
  LoanResponse,
  AmortizationScheduleResponse,
} from '@/lib/types/api.types';

interface PaymentRequest {
  loanId: number;
  amount: number;
  paymentMethod?: string;
  collectorLatitude?: number;
  collectorLongitude?: number;
  clientLatitude?: number;
  clientLongitude?: number;
  qrCode?: string;
  notes?: string;
}

interface PaymentResponse {
  success: boolean;
  paymentId?: number;
  paymentCode?: string;
  amount?: number;
  newBalance?: number;
  gpsValidated?: boolean;
  distanceMeters?: number;
  timestamp?: string;
  error?: string;
  warning?: string;
}

class LoanService {
  private readonly basePath = '/loans';
  private readonly paymentsPath = '/api/v1/payments';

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

  /**
   * Procesar pago con coordenadas GPS para auditoría
   * RF-06: GPS coordinates are required for audit trail
   */
  async processPayment(loanId: string, data: { 
    amount: number; 
    paymentMethod?: string; 
    gpsLatitude?: number; 
    gpsLongitude?: number;
    clientLatitude?: number;
    clientLongitude?: number;
    qrCode?: string;
    notes?: string;
  }): Promise<PaymentResponse> {
    // Obtener ubicación del cobrador si no se proporciona
    let collectorLat = data.gpsLatitude;
    let collectorLng = data.gpsLongitude;
    
    if (!collectorLat || !collectorLng) {
      try {
        const position = await this.getCurrentPosition();
        collectorLat = position.latitude;
        collectorLng = position.longitude;
      } catch (error) {
        console.warn('No se pudo obtener ubicación GPS:', error);
      }
    }
    
    const paymentRequest: PaymentRequest = {
      loanId: parseInt(loanId, 10),
      amount: data.amount,
      paymentMethod: data.paymentMethod || 'EFECTIVO',
      collectorLatitude: collectorLat,
      collectorLongitude: collectorLng,
      clientLatitude: data.clientLatitude,
      clientLongitude: data.clientLongitude,
      qrCode: data.qrCode,
      notes: data.notes
    };
    
    return apiService.post<PaymentResponse>(this.paymentsPath, paymentRequest);
  }

  /**
   * Obtener estadísticas de cobro del día
   */
  async getTodayStats(): Promise<{
    paymentsCount: number;
    totalCollected: number;
    gpsValidatedCount: number;
    qrValidatedCount: number;
  }> {
    return apiService.get(`${this.paymentsPath}/stats/today`);
  }

  /**
   * Obtener pagos realizados hoy
   */
  async getTodayPayments(): Promise<any[]> {
    return apiService.get(`${this.paymentsPath}/today`);
  }

  /**
   * Obtener posición actual del dispositivo
   */
  private getCurrentPosition(): Promise<{ latitude: number; longitude: number }> {
    return new Promise((resolve, reject) => {
      if (!navigator.geolocation) {
        reject(new Error('Geolocalización no soportada'));
        return;
      }
      
      navigator.geolocation.getCurrentPosition(
        (position) => {
          resolve({
            latitude: position.coords.latitude,
            longitude: position.coords.longitude
          });
        },
        (error) => {
          reject(error);
        },
        {
          enableHighAccuracy: true,
          timeout: 10000,
          maximumAge: 0
        }
      );
    });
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

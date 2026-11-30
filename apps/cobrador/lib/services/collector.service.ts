/**
 * Collector Service - Endpoints específicos para cobradores
 * Maneja: clientes asignados, pagos en campo, sincronización GPS
 */

import { apiService } from './api.service';

export interface AssignedClient {
  id: string;
  fullName: string;
  phone: string;
  address: string;
  geoLat: number | null;
  geoLng: number | null;
  loanId: string;
  loanAmount: number;
  amountDue: number;
  dueDate: string;
  status: 'PENDING' | 'PAID' | 'OVERDUE' | 'PARTIAL';
  installmentNumber: number;
  totalInstallments: number;
  lastPaymentDate: string | null;
  photoUrl: string | null;
}

export interface PaymentRequest {
  loanId: string;
  installmentId?: string;
  amount: number;
  paymentMethod: 'CASH' | 'TRANSFER' | 'CARD';
  collectorLatitude: number;
  collectorLongitude: number;
  notes?: string;
  clientSignature?: string; // Base64 encoded
}

export interface PaymentResponse {
  id: string;
  amount: number;
  status: string;
  receiptNumber: string;
  paymentDate: string;
}

export interface CollectorLocation {
  collectorId: string;
  latitude: number;
  longitude: number;
  accuracy: number;
  timestamp: string;
}

class CollectorService {
  private getCollectorId(): string {
    if (typeof window === 'undefined') return '';
    const user = localStorage.getItem('user');
    if (user) {
      const parsed = JSON.parse(user);
      return parsed.id || parsed.userId || '';
    }
    return '';
  }

  /**
   * Obtener clientes asignados al cobrador actual
   */
  async getAssignedClients(): Promise<AssignedClient[]> {
    const collectorId = this.getCollectorId();
    if (!collectorId) {
      throw new Error('No se encontró ID del cobrador');
    }
    
    return apiService.get<AssignedClient[]>(`/api/v1/collectors/${collectorId}/assigned-clients`);
  }

  /**
   * Buscar cliente por teléfono
   */
  async searchClientByPhone(phone: string): Promise<AssignedClient | null> {
    try {
      return await apiService.get<AssignedClient>(`/api/v1/collectors/clients/phone/${phone}`);
    } catch {
      return null;
    }
  }

  /**
   * Buscar cliente por QR code (contiene el ID del cliente o préstamo)
   */
  async getClientByQR(qrCode: string): Promise<AssignedClient | null> {
    try {
      // El QR puede contener un clientId o loanId
      return await apiService.get<AssignedClient>(`/api/v1/collectors/clients/qr/${qrCode}`);
    } catch {
      return null;
    }
  }

  /**
   * Registrar pago en campo
   */
  async registerPayment(payment: PaymentRequest): Promise<PaymentResponse> {
    const collectorId = this.getCollectorId();
    
    return apiService.post<PaymentResponse>('/api/v1/payments/cash', {
      ...payment,
      collectorId,
      paymentDate: new Date().toISOString(),
    });
  }

  /**
   * Enviar ubicación actual del cobrador
   */
  async sendLocation(latitude: number, longitude: number, accuracy: number): Promise<void> {
    const collectorId = this.getCollectorId();
    if (!collectorId) return;

    await apiService.post('/api/v1/collectors/location', {
      collectorId,
      latitude,
      longitude,
      accuracy,
      timestamp: new Date().toISOString(),
    });
  }

  /**
   * Obtener ruta optimizada del día
   */
  async getTodayRoute(): Promise<AssignedClient[]> {
    const collectorId = this.getCollectorId();
    return apiService.get<AssignedClient[]>(`/api/v1/collectors/${collectorId}/route`);
  }

  /**
   * Marcar cliente como visitado (sin pago)
   */
  async markAsVisited(clientId: string, notes: string, latitude: number, longitude: number): Promise<void> {
    const collectorId = this.getCollectorId();
    
    await apiService.post('/api/v1/collectors/visits', {
      collectorId,
      clientId,
      notes,
      latitude,
      longitude,
      visitDate: new Date().toISOString(),
      paymentCollected: false,
    });
  }

  /**
   * Obtener historial de cobros del día
   */
  async getTodayCollections(): Promise<PaymentResponse[]> {
    const collectorId = this.getCollectorId();
    const today = new Date().toISOString().split('T')[0];
    
    return apiService.get<PaymentResponse[]>(
      `/api/v1/collectors/${collectorId}/collections?date=${today}`
    );
  }

  /**
   * Obtener estadísticas del cobrador
   */
  async getStats(): Promise<{
    totalCollected: number;
    paymentsCount: number;
    clientsVisited: number;
    pendingClients: number;
  }> {
    const collectorId = this.getCollectorId();
    return apiService.get(`/api/v1/collectors/${collectorId}/stats`);
  }
}

export const collectorService = new CollectorService();
export default collectorService;

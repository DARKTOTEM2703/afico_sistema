/**
 * Client Service - API client for client operations
 */

import apiService from './api.service';
import type { ClientResponse } from '@/lib/types/api.types';

class ClientService {
  private readonly basePath = '/clients';

  async getClientById(clientId: string): Promise<ClientResponse> {
    return apiService.get<ClientResponse>(`${this.basePath}/${clientId}`);
  }

  async getClientByMagicLink(token: string): Promise<ClientResponse> {
    return apiService.get<ClientResponse>(`${this.basePath}/magic-link/${token}`);
  }

  async getClientByPhone(phone: string): Promise<ClientResponse> {
    return apiService.get<ClientResponse>(`${this.basePath}/phone/${encodeURIComponent(phone)}`);
  }
}

export const clientService = new ClientService();
export default clientService;

import apiService from "./api.service";
import type { ClientResponse } from "@/lib/types/api.types";

class ClientService {
  private readonly basePath = "/clients";

  async getClientByMagicLink(token: string): Promise<ClientResponse> {
    return apiService.get<ClientResponse>(`${this.basePath}/magic-link/${token}`);
  }
}

export const clientService = new ClientService();
export default clientService;

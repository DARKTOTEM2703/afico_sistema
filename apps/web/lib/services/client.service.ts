import type { Client, ClientInput, PortalLink } from "@/lib/types/api.types";
import apiService from "./api.service";

export const clientService = {
  list: (search = "", page = 0, size = 20) => apiService.getPage<Client>("/clients", { search, page, size }),
  create: (client: ClientInput) => apiService.post<Client>("/clients", client),
  update: (id: string, client: ClientInput) => apiService.put<Client>(`/clients/${id}`, client),
  createPortalLink: (id: string) => apiService.post<PortalLink>(`/clients/${id}/portal-link`),
  revokePortalLink: (id: string) => apiService.delete(`/clients/${id}/portal-link`),
};

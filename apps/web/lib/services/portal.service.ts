/** Portal del cliente: el token del enlace es la credencial y solo permite leer. */
import type { Breakdown, Loan, Payment, PortalClient } from "@/lib/types/api.types";
import apiService from "./api.service";

export const portalService = {
  async load(token: string) {
    const id = encodeURIComponent(token);
    const [client, loans, payments] = await Promise.all([
      apiService.public.get<PortalClient>(`/clients/magic-link/${id}`),
      apiService.public.get<Loan[]>(`/loans/by-magic-link/${id}`),
      apiService.public.get<Payment[]>(`/payments/by-magic-link/${id}`),
    ]);
    return { client, loans, payments };
  },
  paymentDetail: (token: string, paymentId: number) =>
    apiService.public.get<Breakdown>(`/loans/by-magic-link/${encodeURIComponent(token)}/payments/${paymentId}/detail`),
};

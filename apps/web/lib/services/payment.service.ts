import type { NewPayment, Payment, PaymentReceipt } from "@/lib/types/api.types";
import apiService from "./api.service";

export const paymentService = {
  list: (from: string, to: string, limit = 500) => apiService.get<Payment[]>("/payments", { from, to, limit }),
  /** Cobros de hoy de la persona que inició sesión. */
  mineToday: () => apiService.get<Payment[]>("/payments/today"),
  byLoan: (loanId: string) => apiService.get<Payment[]>(`/payments/loan/${loanId}`),
  register: (payment: NewPayment) => apiService.post<PaymentReceipt>("/payments", payment),
};

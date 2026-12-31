import type {
  Adjustment,
  AdjustmentEffect,
  AdjustmentInput,
  CashSource,
  Breakdown,
  LoanFinance,
  MoratoryTermsInput,
  Reconciliation,
  TermsChange,
} from "@/lib/types/api.types";
import apiService from "./api.service";

/** Todo cuelga de ["loans", id] en la caché: invalidar los préstamos refresca también lo financiero. */
export const financeService = {
  get: (loanId: string) => apiService.get<LoanFinance>(`/loans/${loanId}/finance`),
  preview: (loanId: string, amount: number) => apiService.post<Breakdown>(`/loans/${loanId}/payment-preview`, { amount }),
  payment: (loanId: string, paymentId: number) => apiService.get<Breakdown>(`/loans/${loanId}/payments/${paymentId}/detail`),
  saveTerms: (loanId: string, terms: MoratoryTermsInput) => apiService.put<LoanFinance>(`/loans/${loanId}/moratory-terms`, terms),
  termsChanges: (loanId: string) => apiService.get<TermsChange[]>(`/loans/${loanId}/moratory-terms/changes`),
  decideTerms: (loanId: string, id: number, decision: "authorize" | "reject") =>
    apiService.post<LoanFinance>(`/loans/${loanId}/moratory-terms/changes/${id}/${decision}`, {}),
  saveConsent: (loanId: string, reference: string) => apiService.put<LoanFinance>(`/loans/${loanId}/advance-consent`, { reference }),
  adjustments: (loanId: string) => apiService.get<Adjustment[]>(`/loans/${loanId}/adjustments`),
  effect: (loanId: string, input: AdjustmentInput) => apiService.post<AdjustmentEffect>(`/loans/${loanId}/adjustments/preview`, input),
  request: (loanId: string, input: AdjustmentInput) => apiService.post<Adjustment>(`/loans/${loanId}/adjustments`, input),
  authorize: (loanId: string, id: number, cashDeliveredBy?: CashSource) =>
    apiService.post<Adjustment>(`/loans/${loanId}/adjustments/${id}/authorize`, { cashDeliveredBy }),
  reject: (loanId: string, id: number) => apiService.post<Adjustment>(`/loans/${loanId}/adjustments/${id}/reject`, {}),
  execute: (loanId: string, id: number, reference: string) =>
    apiService.post<Adjustment>(`/loans/${loanId}/adjustments/${id}/execute`, { reference }),
  reconcile: (loanId: string) => apiService.get<Reconciliation>(`/loans/${loanId}/reconciliation`),
};

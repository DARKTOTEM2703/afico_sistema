import type {
  Dashboard,
  DelinquencyRanges,
  Installment,
  Loan,
  LoanQuote,
  LoanStatement,
  LoanTerms,
  NewLoan,
  PayoffQuote,
  RouteStop,
} from "@/lib/types/api.types";
import apiService from "./api.service";

export interface LoanFilters {
  clientId?: string;
  search?: string;
  status?: string;
  overdue?: boolean;
  page?: number;
  size?: number;
}

export const loanService = {
  list: (filters: LoanFilters = {}) => apiService.getPage<Loan>("/loans", { ...filters }),
  get: (id: string) => apiService.get<Loan>(`/loans/${id}`),
  schedule: (id: string) => apiService.get<Installment[]>(`/loans/${id}/schedule`),
  dashboard: () => apiService.get<Dashboard>("/loans/dashboard"),
  route: () => apiService.get<RouteStop[]>("/loans/route"),
  create: (loan: NewLoan) => apiService.post<Loan>("/loans", loan),
  preview: (terms: LoanTerms & { startDate?: string }) => apiService.post<LoanQuote>("/loans/preview", terms),
  statement: (id: string) => apiService.get<LoanStatement>(`/loans/${id}/statement`),
  saveRanges: (ranges: DelinquencyRanges) => apiService.put<DelinquencyRanges>("/loans/delinquency-ranges", ranges),
  payoff: (id: string) => apiService.get<PayoffQuote>(`/loans/${id}/payoff`),
  payOff: (id: string, input: { amount: number; paymentMethod: string; temporaryId: string }) =>
    apiService.post<unknown>(`/loans/${id}/payoff`, input),
  refinance: (id: string) => apiService.post<Loan>(`/loans/${id}/refinance`),
  assignCollector: (id: string, collectorId: string | null) =>
    apiService.put<Loan>(`/loans/${id}/collector`, { collectorId }),
};
